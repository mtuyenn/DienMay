package com.dienmay.orders.service;

import com.dienmay.common.exception.BusinessException;
import com.dienmay.common.exception.ResourceNotFoundException;
import com.dienmay.orders.config.OrderProperties;
import com.dienmay.orders.dto.VnpayIpnResponse;
import com.dienmay.orders.dto.VnpayReturnView;
import com.dienmay.orders.entity.*;
import com.dienmay.orders.repository.OrderPaymentRepository;
import com.dienmay.orders.repository.OrderRepository;
import com.dienmay.orders.repository.PaymentAttemptRepository;
import com.dienmay.orders.security.CustomerActor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Khởi tạo giao dịch thử. Chỉ IPN đã xác minh mới ghi nhận thanh toán. */
@Service
public class VnpayPaymentService {
    private static final String PAY_URL = "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html";
    private static final String PROVIDER = "VNPAY_SANDBOX";
    private static final DateTimeFormatter VNP_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    public record InitiationResult(String txnRef, String redirectUrl) {}

    private final OrderRepository orders;
    private final OrderPaymentRepository payments;
    private final PaymentAttemptRepository attempts;
    private final OrderLifecycleService lifecycle;
    private final OrderProperties properties;
    private final Clock clock;

    public VnpayPaymentService(OrderRepository orders,
                               OrderPaymentRepository payments,
                               PaymentAttemptRepository attempts,
                               OrderLifecycleService lifecycle,
                               OrderProperties properties,
                               Clock clock) {
        this.orders = orders;
        this.payments = payments;
        this.attempts = attempts;
        this.lifecycle = lifecycle;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public InitiationResult initiateAttempt(String orderCode, CustomerActor actor, String rawClientIp) {
        if (!properties.isVnpaySandboxMode()) {
            throw new BusinessException("Hệ thống chưa bật chế độ VNPAY Sandbox.");
        }
        var cfg = properties.getVnpay();
        if (!cfg.isConfigured()) {
            throw new BusinessException("Chưa cấu hình đầy đủ thông số VNPAY Sandbox trên server.");
        }
        if (!cfg.isAcceptNewAttempts()) {
            throw new BusinessException("Tạm dừng khởi tạo giao dịch VNPAY mới. Các giao dịch đang chờ vẫn được tiếp nhận bình thường.");
        }
        CustomerOrder order = lifecycle.lockOwnedOrder(orderCode, actor);
        LocalDateTime now = LocalDateTime.now(clock);
        if (order.getStatus() == OrderStatus.EXPIRED || order.getExpiresAt() == null || !now.isBefore(order.getExpiresAt())) {
            throw new BusinessException("Đơn đã hết hạn giữ hàng.");
        }
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT || order.getPaymentMethod() != OrderPaymentMethod.ONLINE) {
            throw new BusinessException("Đơn không ở trạng thái chờ thanh toán trực tuyến.");
        }
        if (payments.findByOrderId(order.getId()).filter(p -> "PAID".equals(p.getStatus())).isPresent()) {
            throw new BusinessException("Đơn hàng đã được thanh toán.");
        }

        LocalDateTime expireAt = order.getExpiresAt();
        String txnRef = buildTxnRef(order.getCode());

        PaymentAttempt attempt = new PaymentAttempt();
        attempt.setOrder(order);
        attempt.setProvider(PROVIDER);
        attempt.setTxnRef(txnRef);
        attempt.setAmount(order.getTotalAmount());
        attempt.setCurrency("VND");
        attempt.setStatus(PaymentAttemptStatus.INITIATED);
        attempt.setExpiresAt(expireAt);
        String vnpCreateDate = now.format(VNP_TIME);
        attempt.setVnpCreateDate(vnpCreateDate);
        attempt.setCreatedAt(now);
        attempt.setUpdatedAt(now);
        attempts.saveAndFlush(attempt);

        Map<String, String> params = new LinkedHashMap<>();
        params.put("vnp_Version", "2.1.0");
        params.put("vnp_Command", "pay");
        params.put("vnp_TmnCode", cfg.getTmnCode());
        params.put("vnp_Amount", VnpayCrypto.toVnpayAmount(order.getTotalAmount()));
        params.put("vnp_CurrCode", "VND");
        params.put("vnp_TxnRef", txnRef);
        params.put("vnp_OrderInfo", "Thanh toan don hang " + order.getCode());
        params.put("vnp_OrderType", "other");
        params.put("vnp_Locale", "vn");
        params.put("vnp_ReturnUrl", cfg.getReturnUrl());
        params.put("vnp_IpAddr", sanitizeIp(rawClientIp));
        params.put("vnp_CreateDate", vnpCreateDate);
        params.put("vnp_ExpireDate", expireAt.format(VNP_TIME));

        String signedUrl = VnpayCrypto.buildSignedPayUrl(PAY_URL, params, cfg.getHashSecret());
        return new InitiationResult(txnRef, signedUrl);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public VnpayIpnResponse handleIpn(Map<String, String> params) {
        if (!gatewayEnabled()) {
            return VnpayIpnResponse.unknownError();
        }
        if (!authentic(params)) {
            return VnpayIpnResponse.invalidChecksum();
        }

        String ref = params.get("vnp_TxnRef");
        if (ref == null || ref.isBlank()) {
            return VnpayIpnResponse.orderNotFound();
        }

        // Khóa đơn trước, rồi mới khóa lần thanh toán để cùng thứ tự với luồng xử lý đơn.
        CustomerOrder order = attempts.findOrderId(ref).flatMap(orders::findForUpdate).orElse(null);
        if (order == null) {
            return VnpayIpnResponse.orderNotFound();
        }
        PaymentAttempt attempt = attempts.findByTxnRefForUpdate(ref).orElse(null);
        if (attempt == null || !attempt.getOrder().getId().equals(order.getId())
                || !PROVIDER.equals(attempt.getProvider()) || !ref.equals(attempt.getTxnRef())) {
            return VnpayIpnResponse.orderNotFound();
        }
        if (!amountMatches(params, attempt) || attempt.getAmount().compareTo(order.getTotalAmount()) != 0) {
            return VnpayIpnResponse.invalidAmount();
        }
        if (attempt.getStatus().isTerminal()) {
            return VnpayIpnResponse.orderAlreadyConfirmed();
        }

        LocalDateTime now = LocalDateTime.now(clock);
        recordResult(attempt, params, now);
        if (!"00".equals(attempt.getResponseCode()) || !"00".equals(attempt.getTransactionStatus())) {
            return finishWithoutPayment(attempt, PaymentAttemptStatus.FAILED, "Giao dịch không thành công.");
        }
        if (payments.findByOrderId(order.getId()).isPresent()) {
            return finishWithoutPayment(attempt, PaymentAttemptStatus.DUPLICATE_PAID_REVIEW,
                    "Đơn đã có khoản thu. Không ghi thêm lần thanh toán này.");
        }
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT || order.getPaymentMethod() != OrderPaymentMethod.ONLINE
                || !now.isBefore(attempt.getExpiresAt())
                || order.getExpiresAt() == null || !now.isBefore(order.getExpiresAt())) {
            return finishWithoutPayment(attempt, PaymentAttemptStatus.LATE_PAID_REVIEW,
                    "Đơn đã hủy, hết hạn hoặc không còn chờ thanh toán.");
        }

        if (!lifecycle.recordVnpayPayment(order, attempt, now)) {
            return finishWithoutPayment(attempt, PaymentAttemptStatus.LATE_PAID_REVIEW,
                    "Đơn không còn giữ đủ hàng tại cửa hàng.");
        }
        attempt.setStatus(PaymentAttemptStatus.SUCCEEDED);
        return VnpayIpnResponse.confirmSuccess();
    }

    private void recordResult(PaymentAttempt attempt, Map<String, String> params, LocalDateTime now) {
        attempt.setResponseCode(trimTo(params.get("vnp_ResponseCode"), 16));
        attempt.setTransactionStatus(trimTo(params.get("vnp_TransactionStatus"), 16));
        attempt.setProviderTxnNo(trimTo(params.get("vnp_TransactionNo"), 64));
        attempt.setBankCode(trimTo(params.get("vnp_BankCode"), 32));
        attempt.setPayDate(trimTo(params.get("vnp_PayDate"), 20));
        attempt.setCompletedAt(now);
        attempt.setUpdatedAt(now);
    }

    private VnpayIpnResponse finishWithoutPayment(PaymentAttempt attempt, PaymentAttemptStatus status, String reason) {
        attempt.setStatus(status);
        attempt.setFailureReason(reason);
        // IPN đã được xử lý. Không mở lại đơn cũ hoặc tạo khoản thu thứ hai.
        return VnpayIpnResponse.confirmSuccess();
    }

    private boolean gatewayEnabled() {
        return properties.isVnpaySandboxMode() && properties.getVnpay().isConfigured();
    }

    private boolean authentic(Map<String, String> params) {
        var config = properties.getVnpay();
        return VnpayCrypto.verifySignature(params, config.getHashSecret())
                && config.getTmnCode().equals(params.get("vnp_TmnCode"));
    }

    private boolean amountMatches(Map<String, String> params, PaymentAttempt attempt) {
        String currency = params.getOrDefault("vnp_CurrCode", "VND");
        return "VND".equals(currency) && currency.equals(attempt.getCurrency())
                && VnpayCrypto.parseVnpayAmount(params.get("vnp_Amount"))
                        .filter(value -> value.compareTo(attempt.getAmount()) == 0).isPresent();
    }

    // Trình duyệt có thể về trước IPN. Trên demo cục bộ (confirmOnReturn=true), xác minh chữ ký VNPAY
    // và chốt thanh toán luôn vì máy chủ VNPAY không gọi IPN tới 127.0.0.1 được.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public VnpayReturnView inspectReturn(Map<String, String> params, CustomerActor actor,
                                         Map<String, Long> guestOrders) {
        if (!gatewayEnabled() || !authentic(params)) {
            return invalidReturn();
        }
        String ref = params.get("vnp_TxnRef");
        if (ref == null || ref.isBlank()) {
            return invalidReturn();
        }
        var attempt = attempts.findByTxnRef(ref)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy giao dịch thanh toán."));
        var order = attempt.getOrder();
        Long owner = actor == null ? guestOrders.get(order.getCode()) : actor.customerId();
        if (owner == null || !owner.equals(order.getCustomer().getId())) {
            throw new ResourceNotFoundException("Không tìm thấy đơn hàng.");
        }
        if (!ref.equals(attempt.getTxnRef()) || !amountMatches(params, attempt)) {
            return invalidReturn();
        }
        if (attempt.getStatus() == PaymentAttemptStatus.INITIATED && properties.getVnpay().isConfirmOnReturn()) {
            handleIpn(params);
            attempt = attempts.findByTxnRef(ref).orElse(attempt);
        }
        return switch (attempt.getStatus()) {
            case SUCCEEDED -> result(attempt, "PAID", "VNPAY Sandbox đã xác nhận thanh toán thành công.");
            case INITIATED -> result(attempt, "PROCESSING_IPN", "Đang chờ xác nhận từ VNPAY. Hãy tải lại sau vài giây.");
            case FAILED, EXPIRED -> result(attempt, "FAILED", "Lần thanh toán này chưa thành công. Kiểm tra đơn trước khi thử lại.");
            case LATE_PAID_REVIEW, DUPLICATE_PAID_REVIEW, RESOLVED ->
                    result(attempt, "IGNORED", "Giao dịch đến muộn hoặc trùng. Trạng thái đơn hàng được giữ nguyên.");
        };
    }

    private VnpayReturnView invalidReturn() {
        return new VnpayReturnView(false, null, null, "INVALID_SIGNATURE",
                "Không xác minh được kết quả từ VNPAY. Vui lòng kiểm tra đơn hàng.", null);
    }

    private VnpayReturnView result(PaymentAttempt attempt, String state, String message) {
        return new VnpayReturnView(true, attempt.getOrder().getCode(), attempt.getTxnRef(),
                state, message, attempt.getAmount());
    }

    private String buildTxnRef(String orderCode) {
        String compact = orderCode.replaceAll("[^A-Za-z0-9]", "");
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
        String ref = compact + "T" + suffix;
        return ref.length() <= 64 ? ref : ref.substring(0, 64);
    }

    private String sanitizeIp(String rawIp) {
        if (rawIp == null || rawIp.isBlank()) return "127.0.0.1";
        String first = rawIp.split(",")[0].strip();
        return first.length() <= 45 ? first : "127.0.0.1";
    }

    private String trimTo(String raw, int max) {
        if (raw == null || raw.isBlank()) return null;
        String s = raw.strip();
        return s.length() <= max ? s : s.substring(0, max);
    }
}
