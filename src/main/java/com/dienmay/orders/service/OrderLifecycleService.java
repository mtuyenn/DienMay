package com.dienmay.orders.service;

import com.dienmay.orders.entity.*;
import com.dienmay.orders.dto.OrderView;
import com.dienmay.orders.repository.*;
import com.dienmay.orders.security.CustomerActor;
import com.dienmay.orders.config.OrderProperties;
import com.dienmay.catalog.repository.ProductRepository;
import com.dienmay.inventory.context.*;
import com.dienmay.inventory.repository.SerialItemRepository;
import com.dienmay.inventory.serial.*;
import com.dienmay.inventory.service.StockService;
import com.dienmay.common.exception.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.time.*;
import java.util.*;

@Service
public class OrderLifecycleService {
    private final OrderRepository orders;
    private final OrderItemRepository items;
    private final OrderItemSerialRepository links;
    private final OrderStatusHistoryRepository history;
    private final OrderPaymentRepository payments;
    private final ProductRepository products;
    private final SerialItemRepository serials;
    private final SerialStateService states;
    private final StockService stock;
    private final OrderQueryService views;
    private final OrderProperties properties;
    private final Clock clock;
    @org.springframework.beans.factory.annotation.Autowired(required=false)
    private com.dienmay.loyalty.service.OwnedVoucherService ownedVouchers;

    public OrderLifecycleService(OrderRepository orders, OrderItemRepository items, OrderItemSerialRepository links,
                                 OrderStatusHistoryRepository history, OrderPaymentRepository payments,
                                 ProductRepository products, SerialItemRepository serials, SerialStateService states,
                                 StockService stock, OrderQueryService views, OrderProperties properties, Clock clock) {
        this.orders = orders;
        this.items = items;
        this.links = links;
        this.history = history;
        this.payments = payments;
        this.products = products;
        this.serials = serials;
        this.states = states;
        this.stock = stock;
        this.views = views;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public OrderView pay(String code, CustomerActor actor) {
        if (!properties.isSimulatedOnlinePaymentEnabled()) {
            throw new BusinessException("Thanh toán mô phỏng đang tắt.");
        }
        CustomerOrder order = lockOwnedOrder(code, actor);
        LocalDateTime now = LocalDateTime.now(clock);
        if (order.getStatus() == OrderStatus.EXPIRED || expired(order, now)) {
            throw new BusinessException("Đơn đã hết hạn.");
        }
        if (order.getStatus() == OrderStatus.PLACED && payments.findByOrderId(order.getId())
                .filter(payment -> "PAID".equals(payment.getStatus())).isPresent()) {
            return views.view(order);
        }
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT || order.getPaymentMethod() != OrderPaymentMethod.ONLINE) {
            throw new BusinessException("Đơn không chờ thanh toán ONLINE.");
        }
        if (!recordPayment(order, "SIMULATED", null, ActorType.CUSTOMER, actor.customerId(),
                "Thanh toán mô phỏng thành công", now)) {
            throw new BusinessException("Hàng giữ của đơn không còn hợp lệ.");
        }
        return views.view(order);
    }

    // Đơn đã khóa và IPN đã được xác thực trước khi vào đây.
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean recordVnpayPayment(CustomerOrder order, PaymentAttempt attempt, LocalDateTime now) {
        String transaction = attempt.getProviderTxnNo() == null ? attempt.getTxnRef() : attempt.getProviderTxnNo();
        return recordPayment(order, attempt.getProvider(), attempt.getProviderTxnNo(), ActorType.SYSTEM, null,
                "Thanh toán VNPAY Sandbox thành công (mã GD " + transaction + ")", now);
    }

    private boolean recordPayment(CustomerOrder order, String provider, String transaction, ActorType actorType,
                                  Long actorId, String note, LocalDateTime now) {
        var allocations = lockReservations(order);
        for (var link : allocations) {
            SerialItem serial = link.getSerialItem();
            if (serial.getStatus() != SerialStatus.RESERVED
                    || !serial.getBranch().getId().equals(order.getBranch().getId())) {
                return false;
            }
        }

        LocalDateTime until = now.plusHours(properties.getPlacedHoldHours());
        allocations.forEach(link -> link.getSerialItem().setReservedUntil(until));
        OrderPayment payment = new OrderPayment();
        payment.setOrder(order);
        payment.setAmount(order.getTotalAmount());
        payment.setMethod("ONLINE");
        payment.setProvider(provider);
        payment.setProviderTxnNo(transaction);
        payment.setStatus("PAID");
        payment.setPaidAt(now);
        payments.save(payment);
        order.setExpiresAt(until);
        transition(order, OrderStatus.PLACED, actorType, actorId, note, now);
        return true;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public OrderView cancel(String code, String reason, CustomerActor actor) {
        CustomerOrder order = lockOwnedOrder(code, actor);
        String note = OrderRequests.trim(reason);
        if (note != null && note.length() > 255) throw new BusinessException("Lý do tối đa 255 ký tự.");
        releaseReservation(order, OrderStatus.CANCELLED, ActorType.CUSTOMER, actor.customerId(),
                note == null ? "Khách hủy đơn" : note, LocalDateTime.now(clock));
        return views.view(order);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED)
    public boolean expireOne(Long id, LocalDateTime now) {
        CustomerOrder order = orders.findForUpdate(id).orElse(null);
        // Trong lúc chờ khóa, khách có thể vừa thanh toán và được gia hạn giữ hàng.
        if (order == null || !reservable(order) || !expired(order, now)) return false;
        return releaseReservation(order, OrderStatus.EXPIRED, ActorType.SYSTEM, null, "Hết hạn giữ hàng", now);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void releaseByEmployee(CustomerOrder order, Long employeeId, String reason, LocalDateTime now) {
        releaseReservation(order, OrderStatus.CANCELLED, ActorType.EMPLOYEE, employeeId, reason, now);
    }

    private boolean releaseReservation(CustomerOrder order, OrderStatus target, ActorType actorType,
                                       Long actorId, String reason, LocalDateTime now) {
        OrderStatus status = order.getStatus();
        if (status == OrderStatus.CANCELLED || status == OrderStatus.EXPIRED) return false;
        boolean staffCancellation = actorType == ActorType.EMPLOYEE && target == OrderStatus.CANCELLED
                && StaffOrderRules.isCancellable(status);
        if (!reservable(order) && !staffCancellation) {
            throw new BusinessException("Đơn không còn cho phép hủy hoặc nhả hàng.");
        }

        for (var link : lockReservations(order)) {
            SerialItem serial = link.getSerialItem();
            if (serial.getStatus() != SerialStatus.RESERVED) {
                throw new BusinessException("Serial giữ của đơn không còn ở trạng thái RESERVED.");
            }
            states.transition(serial, SerialStatus.IN_STOCK,
                    new TransitionContext("ORDER", order.getId(), actorType, actorId, reason, null));
            link.setReleasedAt(now);
        }
        for (var item : items.findAllByOrderIdOrderByIdAsc(order.getId())) {
            if (!item.getProduct().isTracksSerial()) {
                stock.release(order.getBranch().getId(), item.getProduct().getId(), item.getQuantity(),
                        new StockContext("ORDER", order.getId(), actorType, actorId, reason));
            }
        }

        // Hủy đơn chỉ hoàn khoản thu mô phỏng. Sandbox không thực hiện giao dịch hoàn tiền.
        payments.findByOrderId(order.getId())
                .filter(payment -> "PAID".equals(payment.getStatus()))
                .filter(payment -> "SIMULATED".equals(payment.getProvider()))
                .ifPresent(payment -> {
                    payment.setStatus("REFUNDED");
                    payment.setRefundedAt(now);
                    payment.setRefundReason(reason);
                    payment.setRefundStatus("SIMULATED_REFUNDED");
                });
        order.setCancelledReason(reason);
        if(ownedVouchers!=null)ownedVouchers.releaseOrder(order.getId());
        order.setExpiresAt(null);
        transition(order, target, actorType, actorId, reason, now);
        return true;
    }

    // Các luồng thu tiền, nhả hàng và xuất hóa đơn khóa theo cùng thứ tự.
    @Transactional(propagation = Propagation.MANDATORY)
    public List<OrderItemSerial> lockReservations(CustomerOrder order) {
        var productIds = items.findAllByOrderIdOrderByIdAsc(order.getId()).stream()
                .map(item -> item.getProduct().getId()).distinct().sorted().toList();
        for (Long id : productIds) {
            products.findForUpdate(id).orElseThrow(() -> new BusinessException("Không tìm thấy sản phẩm của đơn."));
        }
        var allocations = links.findAllByOrderItemOrderIdAndReleasedAtIsNullOrderBySerialItemIdAsc(order.getId());
        for (var link : allocations) {
            var current = serials.findByIdForUpdate(link.getSerialItem().getId())
                    .orElseThrow(() -> new BusinessException("Không tìm thấy hàng đang giữ."));
            link.setSerialItem(current);
        }
        return allocations;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public CustomerOrder lockOwnedOrder(String code, CustomerActor actor) {
        if (actor == null || actor.customerId() == null) {
            throw new ResourceNotFoundException("Không tìm thấy đơn hàng.");
        }
        return orders.findOwnedId(code, actor.customerId()).flatMap(orders::findForUpdate)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng."));
    }

    private boolean reservable(CustomerOrder order) {
        return order.getStatus() == OrderStatus.PENDING_PAYMENT || order.getStatus() == OrderStatus.PLACED;
    }

    private boolean expired(CustomerOrder order, LocalDateTime now) {
        return order.getExpiresAt() != null && !now.isBefore(order.getExpiresAt());
    }

    private void transition(CustomerOrder order, OrderStatus next, ActorType actorType,
                            Long actorId, String reason, LocalDateTime now) {
        OrderStatusHistory event = new OrderStatusHistory();
        event.setOrder(order);
        event.setFromStatus(order.getStatus());
        event.setToStatus(next);
        event.setActorType(actorType);
        event.setActorId(actorId);
        event.setNote(reason);
        event.setChangedAt(now);
        history.save(event);
        order.setStatus(next);
        order.setUpdatedAt(now);
    }
}
