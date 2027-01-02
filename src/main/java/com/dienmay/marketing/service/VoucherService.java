package com.dienmay.marketing.service;

import com.dienmay.common.exception.BusinessException;
import com.dienmay.common.exception.ResourceNotFoundException;
import com.dienmay.marketing.dto.VoucherForm;
import com.dienmay.marketing.dto.VoucherPreview;
import com.dienmay.marketing.dto.VoucherView;
import com.dienmay.marketing.entity.ApprovalStatus;
import com.dienmay.marketing.entity.DiscountType;
import com.dienmay.marketing.entity.Voucher;
import com.dienmay.marketing.repository.VoucherRepository;
import com.dienmay.organization.entity.Employee;
import com.dienmay.organization.repository.EmployeeRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

@Service
@Transactional(readOnly = true)
public class VoucherService {
    private final VoucherRepository vouchers;
    private final EmployeeRepository employees;
    private final Clock clock;
    private com.dienmay.loyalty.service.OwnedVoucherService owned;

    public VoucherService(VoucherRepository vouchers, EmployeeRepository employees, ObjectProvider<Clock> clockProvider) {
        this.vouchers = vouchers;
        this.employees = employees;
        this.clock = clockProvider.getIfAvailable(Clock::systemDefaultZone);
    }
    @org.springframework.beans.factory.annotation.Autowired
    public VoucherService(VoucherRepository vouchers,EmployeeRepository employees,ObjectProvider<Clock> clocks,
            com.dienmay.loyalty.service.OwnedVoucherService owned){this(vouchers,employees,clocks);this.owned=owned;}

    public List<VoucherView> list(ApprovalStatus status) {
        LocalDateTime now = LocalDateTime.now(clock);
        return vouchers.findAllByOptionalStatus(status).stream().map(v -> toView(v, now)).toList();
    }

    @Transactional
    public Long submit(VoucherForm form, Long actorId) {
        if (form == null) {
            throw new BusinessException("Thiếu thông tin mã giảm giá.");
        }
        String code = normalizeCode(form.getCode());
        if (code == null || !code.matches("[A-Z0-9_-]{4,40}")) {
            throw new BusinessException("Mã voucher cần 4–40 ký tự chữ in hoa, số, gạch dưới hoặc gạch ngang.");
        }
        if(com.dienmay.loyalty.service.OwnedVoucherService.personal(code))throw new BusinessException("Tiền tố LP- dành cho voucher đổi điểm cá nhân.");
        if (vouchers.existsByCode(code)) {
            throw new BusinessException("Mã voucher " + code + " đã tồn tại.");
        }
        String name = trim(form.getName());
        if (name == null || name.length() < 3 || name.length() > 120) {
            throw new BusinessException("Tên chương trình voucher cần 3–120 ký tự.");
        }
        DiscountType type = form.getDiscountType() == null ? DiscountType.FIXED_AMOUNT : form.getDiscountType();
        BigDecimal value = validatePositiveMoney(form.getDiscountValue(), "Giá trị giảm");
        if (type == DiscountType.PERCENT && (value.compareTo(BigDecimal.ONE) < 0 || value.compareTo(new BigDecimal("50")) > 0)) {
            throw new BusinessException("Mức giảm theo % phải từ 1% đến tối đa 50%.");
        }
        BigDecimal maxDiscount = form.getMaxDiscountAmount() == null ? null : validatePositiveMoney(form.getMaxDiscountAmount(), "Mức giảm tối đa");
        BigDecimal minOrder = form.getMinOrderAmount() == null ? BigDecimal.ZERO : validateNonNegativeMoney(form.getMinOrderAmount(), "Đơn tối thiểu");
        if (form.getUsageLimit() < 1 || form.getUsageLimit() > 100000) {
            throw new BusinessException("Số lượt sử dụng phải từ 1 đến 100.000.");
        }
        LocalDateTime startsAt = parseDateTime(form.getStartsAt(), "Thời gian bắt đầu");
        LocalDateTime endsAt = parseDateTime(form.getEndsAt(), "Thời gian kết thúc");
        if (!endsAt.isAfter(startsAt)) {
            throw new BusinessException("Thời gian kết thúc phải sau thời gian bắt đầu.");
        }

        Employee creator = requireActiveAdmin(actorId);

        LocalDateTime now = LocalDateTime.now(clock);
        Voucher v = new Voucher();
        v.setCode(code);
        v.setName(name);
        v.setDescription(trim(form.getDescription()));
        v.setDiscountType(type);
        v.setDiscountValue(value);
        v.setMaxDiscountAmount(maxDiscount);
        v.setMinOrderAmount(minOrder);
        v.setUsageLimit(form.getUsageLimit());
        v.setUsedCount(0);
        v.setStartsAt(startsAt);
        v.setEndsAt(endsAt);
        v.setCreatedBy(creator);
        v.setCreatedAt(now);
        v.setUpdatedAt(now);
        v.setStatus(ApprovalStatus.PENDING_APPROVAL);
        return vouchers.saveAndFlush(v).getId();
    }

    @Transactional
    public void approve(Long id, Long adminId) {
        Employee admin = requireActiveAdmin(adminId);
        Voucher v = vouchers.findForUpdate(id).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy mã voucher."));
        if (v.getStatus() != ApprovalStatus.PENDING_APPROVAL) {
            throw new BusinessException("Chỉ được phê duyệt mã voucher đang ở trạng thái Chờ duyệt.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        v.setStatus(ApprovalStatus.APPROVED);
        v.setApprovedBy(admin);
        v.setApprovedAt(now);
        v.setRejectionReason(null);
        v.setUpdatedAt(now);
        vouchers.saveAndFlush(v);
    }

    @Transactional
    public void reject(Long id, Long adminId, String reason) {
        Employee admin = requireActiveAdmin(adminId);
        String cleanReason = trim(reason);
        if (cleanReason == null || cleanReason.length() < 3) {
            throw new BusinessException("Vui lòng nhập lý do từ chối (tối thiểu 3 ký tự).");
        }
        Voucher v = vouchers.findForUpdate(id).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy mã voucher."));
        if (v.getStatus() != ApprovalStatus.PENDING_APPROVAL) {
            throw new BusinessException("Chỉ được từ chối mã voucher đang Chờ duyệt.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        v.setStatus(ApprovalStatus.REJECTED);
        v.setApprovedBy(admin);
        v.setApprovedAt(now);
        v.setRejectionReason(cleanReason.length() > 255 ? cleanReason.substring(0, 255) : cleanReason);
        v.setUpdatedAt(now);
        vouchers.saveAndFlush(v);
    }

    @Transactional
    public void disable(Long id, Long adminId) {
        requireActiveAdmin(adminId);
        Voucher v = vouchers.findForUpdate(id).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy mã voucher."));
        if (v.getStatus() != ApprovalStatus.APPROVED) {
            throw new BusinessException("Chỉ có thể tạm ngưng mã voucher đang được duyệt.");
        }
        v.setStatus(ApprovalStatus.DISABLED);
        v.setUpdatedAt(LocalDateTime.now(clock));
        vouchers.saveAndFlush(v);
    }

    public VoucherPreview preview(String rawCode, BigDecimal subtotal) {
        String code = normalizeCode(rawCode);
        if(code!=null&&(!code.matches("[A-Z0-9_-]{4,40}")||com.dienmay.loyalty.service.OwnedVoucherService.personal(code)))
            return new VoucherPreview(false,code,BigDecimal.ZERO,subtotal==null?BigDecimal.ZERO:subtotal,"Mỗi đơn chỉ dùng 1 mã. Voucher cá nhân cần đúng tài khoản sở hữu.");
        if (code == null) {
            return new VoucherPreview(false, "", BigDecimal.ZERO, subtotal == null ? BigDecimal.ZERO : subtotal, "Vui lòng nhập mã giảm giá.");
        }
        if (subtotal == null || subtotal.signum() <= 0) {
            return new VoucherPreview(false, code, BigDecimal.ZERO, BigDecimal.ZERO, "Giỏ hàng trống, chưa thể áp dụng mã.");
        }
        Voucher v = vouchers.findByCode(code).orElse(null);
        if (v == null) {
            return new VoucherPreview(false, code, BigDecimal.ZERO, subtotal, "Mã giảm giá không tồn tại.");
        }
        try {
            BigDecimal discount = computeDiscount(v, subtotal, LocalDateTime.now(clock));
            BigDecimal finalTotal = subtotal.subtract(discount).max(BigDecimal.ZERO);
            return new VoucherPreview(true, v.getCode(), discount, finalTotal, "Áp dụng thành công mã " + v.getCode() + " (" + v.getName() + ").");
        } catch (BusinessException error) {
            return new VoucherPreview(false, v.getCode(), BigDecimal.ZERO, subtotal, error.getMessage());
        }
    }

    @Transactional
    public BigDecimal redeemForOrder(String rawCode, BigDecimal subtotal) {
        String code = normalizeCode(rawCode);
        if(code!=null&&(!code.matches("[A-Z0-9_-]{4,40}")||com.dienmay.loyalty.service.OwnedVoucherService.personal(code)))throw new BusinessException("Mỗi đơn chỉ được áp dụng 1 mã giảm giá hợp lệ.");
        if (code == null) {
            return BigDecimal.ZERO;
        }
        Voucher v = vouchers.findForUpdateByCode(code)
                .orElseThrow(() -> new BusinessException("Mã giảm giá " + code + " không tồn tại."));
        LocalDateTime now = LocalDateTime.now(clock);
        BigDecimal discount = computeDiscount(v, subtotal, now);
        v.setUsedCount(v.getUsedCount() + 1);
        v.setUpdatedAt(now);
        vouchers.saveAndFlush(v);
        return discount;
    }
    public VoucherPreview preview(String code,BigDecimal subtotal,Long customerId){
        code=normalizeCode(code);
        if(code!=null&&code.matches("[A-Z0-9_-]{4,40}")&&com.dienmay.loyalty.service.OwnedVoucherService.personal(code)&&owned!=null)return owned.preview(code,subtotal,customerId);
        return preview(code,subtotal);
    }
    @Transactional
    public BigDecimal redeemForOrder(String code,BigDecimal subtotal,Long customerId){
        code=singleCode(code);
        if(com.dienmay.loyalty.service.OwnedVoucherService.personal(code)&&owned!=null)return owned.reserve(code,subtotal,customerId);
        return redeemForOrder(code,subtotal);
    }
    @Transactional(propagation=org.springframework.transaction.annotation.Propagation.MANDATORY)
    public void attachToOrder(String code,long customerId,long orderId){if(com.dienmay.loyalty.service.OwnedVoucherService.personal(code)&&owned!=null)owned.attach(code,customerId,orderId);}
    public java.util.List<com.dienmay.loyalty.service.OwnedVoucherService.Owned> wallet(long customerId,BigDecimal subtotal){return owned==null?java.util.List.of():owned.wallet(customerId,subtotal);}
    public static String singleCode(String raw){String code=normalizeCode(raw);if(code!=null&&!code.matches("[A-Z0-9_-]{4,40}"))throw new BusinessException("Mỗi đơn chỉ được áp dụng 1 mã giảm giá; không ghép nhiều mã.");return code;}

    public static String normalizeCode(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return raw.strip().toUpperCase(Locale.ROOT);
    }

    private BigDecimal computeDiscount(Voucher v, BigDecimal subtotal, LocalDateTime now) {
        if (v.getStatus() != ApprovalStatus.APPROVED) {
            throw new BusinessException("Mã giảm giá chưa được kích hoạt hoặc đã ngừng áp dụng.");
        }
        if (now.isBefore(v.getStartsAt()) || now.isAfter(v.getEndsAt())) {
            throw new BusinessException("Mã giảm giá đã hết hạn hoặc chưa đến thời gian áp dụng.");
        }
        if (v.getUsedCount() >= v.getUsageLimit()) {
            throw new BusinessException("Mã giảm giá đã hết lượt sử dụng.");
        }
        if (subtotal.compareTo(v.getMinOrderAmount()) < 0) {
            throw new BusinessException("Đơn hàng chưa đạt giá trị tối thiểu để áp dụng mã này.");
        }
        BigDecimal discount;
        if (v.getDiscountType() == DiscountType.PERCENT) {
            discount = subtotal.multiply(v.getDiscountValue())
                    .divide(new BigDecimal("100"), 0, RoundingMode.FLOOR)
                    .setScale(2, RoundingMode.UNNECESSARY);
            if (v.getMaxDiscountAmount() != null && discount.compareTo(v.getMaxDiscountAmount()) > 0) {
                discount = v.getMaxDiscountAmount().setScale(2, RoundingMode.FLOOR);
            }
        } else {
            discount = v.getDiscountValue().setScale(2, RoundingMode.FLOOR);
        }
        // Không giảm quá tổng tiền hàng (giữ tổng thanh toán tối thiểu > 0 hoặc >= 1.000đ).
        BigDecimal maxAllowed = subtotal.subtract(new BigDecimal("1000.00")).max(BigDecimal.ZERO);
        if (discount.compareTo(maxAllowed) > 0) {
            discount = maxAllowed;
        }
        return discount.setScale(0, RoundingMode.FLOOR).setScale(2);
    }

    private VoucherView toView(Voucher v, LocalDateTime now) {
        boolean live = v.getStatus() == ApprovalStatus.APPROVED
                && !now.isBefore(v.getStartsAt()) && !now.isAfter(v.getEndsAt())
                && v.getUsedCount() < v.getUsageLimit();
        return new VoucherView(
                v.getId(), v.getCode(), v.getName(), v.getDescription(),
                v.getDiscountType(), v.getDiscountValue(), v.getMaxDiscountAmount(), v.getMinOrderAmount(),
                v.getUsageLimit(), v.getUsedCount(), v.getStartsAt(), v.getEndsAt(),
                v.getStatus(), v.getCreatedBy().getFullName(),
                v.getApprovedBy() == null ? null : v.getApprovedBy().getFullName(),
                v.getApprovedAt(), v.getRejectionReason(), live
        );
    }

    private Employee requireActiveAdmin(Long adminId) {
        Employee e = employees.findById(adminId)
                .filter(Employee::isActive)
                .orElseThrow(() -> new AccessDeniedException("Tài khoản không còn hoạt động."));
        if (!"ADMIN".equals(e.getRole().getCode())) {
            throw new AccessDeniedException("Chỉ ADMIN mới được phê duyệt hoặc tạm ngưng khuyến mãi.");
        }
        return e;
    }

    private BigDecimal validatePositiveMoney(BigDecimal value, String label) {
        if (value == null || value.signum() <= 0 || value.compareTo(new BigDecimal("999999999999")) > 0) {
            throw new BusinessException(label + " phải lớn hơn 0.");
        }
        return value.setScale(0, RoundingMode.HALF_UP).setScale(2);
    }

    private BigDecimal validateNonNegativeMoney(BigDecimal value, String label) {
        if (value == null || value.signum() < 0 || value.compareTo(new BigDecimal("999999999999")) > 0) {
            throw new BusinessException(label + " không được âm.");
        }
        return value.setScale(0, RoundingMode.HALF_UP).setScale(2);
    }

    private LocalDateTime parseDateTime(String raw, String label) {
        if (raw == null || raw.isBlank()) {
            throw new BusinessException("Vui lòng chọn " + label.toLowerCase(Locale.ROOT) + ".");
        }
        try {
            return LocalDateTime.parse(raw.strip());
        } catch (DateTimeParseException error) {
            throw new BusinessException(label + " không đúng định dạng ngày giờ.");
        }
    }

    private String trim(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
