package com.dienmay.sales.service;

import com.dienmay.catalog.entity.Product;
import com.dienmay.catalog.entity.ProductStatus;
import com.dienmay.catalog.repository.ProductRepository;
import com.dienmay.common.exception.BusinessException;
import com.dienmay.common.exception.ResourceNotFoundException;
import com.dienmay.customer.service.CustomerService;
import com.dienmay.marketing.service.PromotionCampaignService;
import com.dienmay.orders.config.OrderProperties;
import com.dienmay.orders.service.VnpayCrypto;
import com.dienmay.organization.entity.Employee;
import com.dienmay.organization.repository.EmployeeRepository;
import com.dienmay.sales.dto.*;
import com.dienmay.sales.entity.*;
import com.dienmay.sales.repository.InstallmentContractRepository;
import com.dienmay.sales.repository.InstallmentPlanRepository;
import com.dienmay.sales.repository.InstallmentScheduleRepository;
import com.dienmay.sales.security.SalesAccess;
import com.dienmay.sales.security.SalesActor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.mapping;
import static java.util.stream.Collectors.toList;

@Service
public class InstallmentService {
    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.BASIC_ISO_DATE;
    private static final DateTimeFormatter VNP_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final String VNPAY_PAY_URL = "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html";

    private final InstallmentPlanRepository plans;
    private final InstallmentContractRepository contracts;
    private final InstallmentScheduleRepository schedules;
    private final SalesAccess access;
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final ObjectProvider<EmployeeRepository> employees;
    private final ObjectProvider<CustomerService> customers;
    private final ObjectProvider<ProductRepository> products;
    private final ObjectProvider<PromotionCampaignService> campaigns;
    private final ObjectProvider<OrderProperties> orderProperties;

    public InstallmentService(InstallmentPlanRepository plans,
                              InstallmentContractRepository contracts,
                              InstallmentScheduleRepository schedules,
                              SalesAccess access,
                              JdbcTemplate jdbc,
                              Clock clock) {
        this(plans, contracts, schedules, access, jdbc, clock, null, null, null, null, null);
    }

    @Autowired
    public InstallmentService(InstallmentPlanRepository plans,
                              InstallmentContractRepository contracts,
                              InstallmentScheduleRepository schedules,
                              SalesAccess access,
                              JdbcTemplate jdbc,
                              Clock clock,
                              ObjectProvider<EmployeeRepository> employees,
                              ObjectProvider<CustomerService> customers,
                              ObjectProvider<ProductRepository> products,
                              ObjectProvider<PromotionCampaignService> campaigns,
                              ObjectProvider<OrderProperties> orderProperties) {
        this.plans = plans;
        this.contracts = contracts;
        this.schedules = schedules;
        this.access = access;
        this.jdbc = jdbc;
        this.clock = clock;
        this.employees = employees;
        this.customers = customers;
        this.products = products;
        this.campaigns = campaigns;
        this.orderProperties = orderProperties;
    }

    @Transactional(readOnly = true)
    public List<InstallmentSimulationView> simulate(BigDecimal orderAmount) {
        if (orderAmount == null || orderAmount.signum() <= 0) return List.of();
        BigDecimal clean = InvoiceWriter.money(orderAmount, "Giá trị đơn hàng");
        List<InstallmentSimulationView> out = new ArrayList<>();
        for (var plan : plans.findAllByActiveTrueOrderByTermMonthsAsc()) {
            if (clean.compareTo(plan.getMinOrderAmount()) < 0) continue;
            var calc = InstallmentCalculator.calculate(clean, null, plan.getDownPaymentPercent(), plan.getMonthlyInterestRate(), plan.getTermMonths());
            out.add(new InstallmentSimulationView(
                    plan.getId(), plan.getCode(), plan.getName(), plan.getProviderName(),
                    plan.getTermMonths(), plan.getMonthlyInterestRate(),
                    calc.downPayment(), calc.financed(), calc.totalInterest(), calc.totalPayable(), calc.monthlyAmount()));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public List<InstallmentPlan> activePlans() {
        return plans.findAllByActiveTrueOrderByTermMonthsAsc();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public InstallmentContractView createContract(InstallmentCreateForm form, SalesActor actor) {
        var employee = access.validate(actor);
        if (form == null || form.getPlanId() == null) {
            throw new BusinessException("Vui lòng chọn gói trả góp.");
        }
        InstallmentPlan plan = plans.findById(form.getPlanId())
                .filter(InstallmentPlan::isActive)
                .orElseThrow(() -> new BusinessException("Gói trả góp không tồn tại hoặc đã ngừng áp dụng."));
        String name = trimTo(form.getCustomerName(), 120);
        if (name == null || name.length() < 2) {
            throw new BusinessException("Vui lòng nhập họ tên khách hàng làm hồ sơ trả góp.");
        }
        String phone = com.dienmay.common.VietnamesePhone.normalize(form.getCustomerPhone());
        if (!com.dienmay.common.VietnamesePhone.isMobile(phone)) {
            throw new BusinessException("Số điện thoại khách hàng không hợp lệ.");
        }
        String last4 = trimTo(form.getIdCardLast4(), 8);
        if (last4 != null && !last4.matches("\\d{4}")) {
            throw new BusinessException("Chỉ nhập đúng 4 số cuối CCCD để bảo mật thông tin khách hàng.");
        }
        BigDecimal principal = InvoiceWriter.money(form.getPrincipalAmount(), "Giá trị sản phẩm trả góp");
        if (principal.compareTo(plan.getMinOrderAmount()) < 0) {
            throw new BusinessException("Gói " + plan.getName() + " yêu cầu giá trị tối thiểu " + plan.getMinOrderAmount().toBigInteger() + " đ.");
        }
        var calc = InstallmentCalculator.calculate(principal, form.getDownPaymentAmount(),
                plan.getDownPaymentPercent(), plan.getMonthlyInterestRate(), plan.getTermMonths());
        Long branchId = employee.getBranch().getId();
        if (form.getInvoiceId() != null) {
            // Khóa và xác minh hóa đơn liên kết (tồn tại, cùng chi nhánh, chưa hủy, khớp số tiền, chưa thu vượt trả trước, chưa gắn HĐ trả góp khác)
            var invRows = jdbc.queryForList(
                    "SELECT id, branch_id, status, total_amount FROM invoice WHERE id = ? FOR UPDATE",
                    form.getInvoiceId());
            if (invRows.isEmpty()) {
                throw new BusinessException("Không tìm thấy hóa đơn liên kết #" + form.getInvoiceId() + ".");
            }
            var inv = invRows.getFirst();
            if (!branchId.equals(((Number) inv.get("branch_id")).longValue())) {
                throw new AccessDeniedException("Hóa đơn liên kết không thuộc chi nhánh hiện tại.");
            }
            if (!"COMPLETED".equals(inv.get("status"))) {
                throw new BusinessException("Chỉ được liên kết hợp đồng trả góp với hóa đơn đã hoàn tất (COMPLETED).");
            }
            BigDecimal invTotal = (BigDecimal) inv.get("total_amount");
            if (invTotal == null || invTotal.compareTo(principal) != 0) {
                throw new BusinessException("Giá trị sản phẩm trả góp phải khớp tổng tiền hóa đơn liên kết (" + (invTotal == null ? 0 : invTotal.toBigInteger()) + " đ).");
            }
            BigDecimal netPaid = jdbc.queryForObject(
                    "SELECT COALESCE(SUM(p.amount), 0) - COALESCE((SELECT SUM(pr.amount) FROM payment_refund pr JOIN payment p2 ON p2.id = pr.payment_id WHERE p2.invoice_id = ?), 0) "
                            + "FROM payment p WHERE p.invoice_id = ?",
                    BigDecimal.class, form.getInvoiceId(), form.getInvoiceId());
            if (netPaid != null && netPaid.compareTo(calc.downPayment()) > 0) {
                throw new BusinessException("Hóa đơn #" + form.getInvoiceId() + " đã thu " + netPaid.toBigInteger()
                        + " đ (vượt số tiền trả trước " + calc.downPayment().toBigInteger() + " đ); không thể gắn hợp đồng trả góp để tránh thu trùng.");
            }
            Integer existing = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM installment_contract WHERE invoice_id = ?", Integer.class, form.getInvoiceId());
            if (existing != null && existing > 0) {
                throw new BusinessException("Hóa đơn #" + form.getInvoiceId() + " đã được gắn với một hợp đồng trả góp khác.");
            }
        }

        LocalDateTime now = LocalDateTime.now(clock);
        String code = "HDTG-" + now.toLocalDate().format(DAY_FMT) + "-"
                + UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase(Locale.ROOT);

        InstallmentContract c = new InstallmentContract();
        c.setContractCode(code);
        c.setInvoiceId(form.getInvoiceId());
        c.setBranchId(branchId);
        c.setPlanId(plan.getId());
        c.setCustomerName(name);
        c.setCustomerPhone(phone);
        c.setIdCardLast4(last4);
        c.setPrincipalAmount(calc.principal());
        c.setDownPaymentAmount(calc.downPayment());
        c.setFinancedAmount(calc.financed());
        c.setTotalInterest(calc.totalInterest());
        c.setTotalPayable(calc.totalPayable());
        c.setPaidAmount(BigDecimal.ZERO.setScale(2));
        c.setTermMonths(plan.getTermMonths());
        c.setMonthlyAmount(calc.monthlyAmount());
        c.setStatus(InstallmentContractStatus.PENDING_APPROVAL);
        c.setNote(trimTo(form.getNote(), 255));
        c.setCreatedBy(actor.employeeId());
        c.setCreatedAt(now);
        c.setUpdatedAt(now);
        c = contracts.saveAndFlush(c);

        LocalDate baseDate = now.toLocalDate();
        if (calc.downPayment().signum() > 0) {
            InstallmentSchedule dp = new InstallmentSchedule();
            dp.setContractId(c.getId());
            dp.setInstallmentNo(0);
            dp.setDueDate(baseDate);
            dp.setDueAmount(calc.downPayment());
            dp.setPaidAmount(BigDecimal.ZERO.setScale(2));
            dp.setStatus(InstallmentScheduleStatus.PENDING);
            schedules.save(dp);
        }
        for (int i = 0; i < calc.scheduleAmounts().size(); i++) {
            InstallmentSchedule sch = new InstallmentSchedule();
            sch.setContractId(c.getId());
            sch.setInstallmentNo(i + 1);
            sch.setDueDate(baseDate.plusMonths(i + 1L));
            sch.setDueAmount(calc.scheduleAmounts().get(i));
            sch.setPaidAmount(BigDecimal.ZERO.setScale(2));
            sch.setStatus(InstallmentScheduleStatus.PENDING);
            schedules.save(sch);
        }
        schedules.flush();
        return getContract(c.getId(), actor);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public InstallmentContractView applyByCustomer(Long productId, Long planId, String idCardLast4, String note, Long customerId) {
        if (customerId == null) {
            throw new BusinessException("Vui lòng đăng nhập tài khoản khách hàng để đăng ký mua trả góp.");
        }
        if (productId == null || planId == null) {
            throw new BusinessException("Vui lòng chọn sản phẩm và gói trả góp.");
        }
        CustomerService customerSvc = customers == null ? null : customers.getIfAvailable();
        ProductRepository productRepo = products == null ? null : products.getIfAvailable();
        EmployeeRepository employeeRepo = employees == null ? null : employees.getIfAvailable();
        if (customerSvc == null || productRepo == null || employeeRepo == null) {
            throw new BusinessException("Hệ thống chưa sẵn sàng xử lý đăng ký trả góp.");
        }
        var profile = customerSvc.get(customerId);
        if (profile == null) {
            throw new BusinessException("Không tìm thấy thông tin tài khoản khách hàng.");
        }
        Product product = productRepo.findById(productId)
                .filter(p -> p.getStatus() == ProductStatus.ACTIVE)
                .orElseThrow(() -> new BusinessException("Sản phẩm không tồn tại hoặc đã ngừng kinh doanh."));
        InstallmentPlan plan = plans.findById(planId)
                .filter(InstallmentPlan::isActive)
                .orElseThrow(() -> new BusinessException("Gói trả góp không tồn tại hoặc đã ngừng áp dụng."));
        String last4 = trimTo(idCardLast4, 8);
        if (last4 == null || !last4.matches("\\d{4}")) {
            throw new BusinessException("Vui lòng nhập đúng 4 số cuối CCCD để đăng ký hồ sơ trả góp.");
        }
        PromotionCampaignService campaignSvc = campaigns == null ? null : campaigns.getIfAvailable();
        BigDecimal effectivePrice = campaignSvc == null
                ? product.getPrice()
                : campaignSvc.activeDealForProduct(product.getId()).map(d -> d.salePrice()).orElse(product.getPrice());
        BigDecimal principal = InvoiceWriter.money(effectivePrice, "Giá trị sản phẩm trả góp");
        if (principal.compareTo(plan.getMinOrderAmount()) < 0) {
            throw new BusinessException("Gói " + plan.getName() + " yêu cầu sản phẩm giá từ " + plan.getMinOrderAmount().toBigInteger() + " đ.");
        }
        Employee admin = employeeRepo.findActiveAdmins(PageRequest.of(0, 1)).stream().findFirst()
                .orElseThrow(() -> new BusinessException("Không tìm thấy tài khoản quản trị tiếp nhận hồ sơ."));
        String phone = com.dienmay.common.VietnamesePhone.normalize(profile.phone());
        var calc = InstallmentCalculator.calculate(principal, null,
                plan.getDownPaymentPercent(), plan.getMonthlyInterestRate(), plan.getTermMonths());
        LocalDateTime now = LocalDateTime.now(clock);
        String code = "HDTG-" + now.toLocalDate().format(DAY_FMT) + "-"
                + UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase(Locale.ROOT);
        String cleanNote = trimTo(note, 120);
        String fullNote = trimTo("SP: " + product.getName() + " (" + product.getSku() + ")" + (cleanNote != null ? " — " + cleanNote : ""), 255);

        InstallmentContract c = new InstallmentContract();
        c.setContractCode(code);
        c.setBranchId(admin.getBranch().getId());
        c.setPlanId(plan.getId());
        c.setCustomerName(trimTo(profile.fullName(), 120));
        c.setCustomerPhone(phone);
        c.setIdCardLast4(last4);
        c.setPrincipalAmount(calc.principal());
        c.setDownPaymentAmount(calc.downPayment());
        c.setFinancedAmount(calc.financed());
        c.setTotalInterest(calc.totalInterest());
        c.setTotalPayable(calc.totalPayable());
        c.setPaidAmount(BigDecimal.ZERO.setScale(2));
        c.setTermMonths(plan.getTermMonths());
        c.setMonthlyAmount(calc.monthlyAmount());
        c.setStatus(InstallmentContractStatus.PENDING_APPROVAL);
        c.setNote(fullNote);
        c.setCreatedBy(admin.getId());
        c.setCreatedAt(now);
        c.setUpdatedAt(now);
        c = contracts.saveAndFlush(c);

        LocalDate baseDate = now.toLocalDate();
        if (calc.downPayment().signum() > 0) {
            InstallmentSchedule dp = new InstallmentSchedule();
            dp.setContractId(c.getId());
            dp.setInstallmentNo(0);
            dp.setDueDate(baseDate);
            dp.setDueAmount(calc.downPayment());
            dp.setPaidAmount(BigDecimal.ZERO.setScale(2));
            dp.setStatus(InstallmentScheduleStatus.PENDING);
            schedules.save(dp);
        }
        for (int i = 0; i < calc.scheduleAmounts().size(); i++) {
            InstallmentSchedule sch = new InstallmentSchedule();
            sch.setContractId(c.getId());
            sch.setInstallmentNo(i + 1);
            sch.setDueDate(baseDate.plusMonths(i + 1L));
            sch.setDueAmount(calc.scheduleAmounts().get(i));
            sch.setPaidAmount(BigDecimal.ZERO.setScale(2));
            sch.setStatus(InstallmentScheduleStatus.PENDING);
            schedules.save(sch);
        }
        schedules.flush();
        return getContractViewById(c.getId());
    }

    @Transactional(readOnly = true)
    public List<InstallmentContractView> listForCustomer(Long customerId) {
        if (customerId == null) return List.of();
        CustomerService customerSvc = customers == null ? null : customers.getIfAvailable();
        if (customerSvc == null) return List.of();
        var profile = customerSvc.get(customerId);
        if (profile == null || profile.phone() == null) return List.of();
        String phone = com.dienmay.common.VietnamesePhone.normalize(profile.phone());
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT c.*, b.name AS branch_name, p.name AS plan_name, p.provider_name "
                        + "FROM installment_contract c "
                        + "JOIN branch b ON b.id = c.branch_id "
                        + "JOIN installment_plan p ON p.id = c.plan_id "
                        + "WHERE c.customer_phone = ? ORDER BY c.created_at DESC, c.id DESC LIMIT 50",
                phone);
        if (rows.isEmpty()) return List.of();
        List<Long> contractIds = rows.stream().map(row -> ((Number) row.get("id")).longValue()).toList();
        var byContract = schedules.findAllByContractIdInOrderByContractIdAscInstallmentNoAsc(contractIds)
                .stream().collect(groupingBy(InstallmentSchedule::getContractId, mapping(this::scheduleView, toList())));
        return rows.stream().map(row -> mapContract(row,
                byContract.getOrDefault(((Number) row.get("id")).longValue(), List.of()))).toList();
    }

    @Transactional(readOnly = true)
    public boolean isVnpayOnlineAvailable() {
        OrderProperties props = orderProperties == null ? null : orderProperties.getIfAvailable();
        return props != null && props.isVnpaySandboxMode() && props.getVnpay().isConfigured();
    }

    @Transactional(readOnly = true)
    public String initiateCustomerVnpayPayment(Long contractId, Long scheduleId, Long customerId, String rawClientIp) {
        OrderProperties props = orderProperties == null ? null : orderProperties.getIfAvailable();
        if (props == null || !props.isVnpaySandboxMode() || !props.getVnpay().isConfigured()) {
            throw new BusinessException("Hệ thống chưa cấu hình cổng thanh toán VNPAY Sandbox.");
        }
        String phone = verifiedCustomerPhone(customerId);
        InstallmentContract c = contracts.findById(contractId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hợp đồng trả góp."));
        if (!phone.equals(c.getCustomerPhone())) {
            throw new ResourceNotFoundException("Không tìm thấy hợp đồng trả góp.");
        }
        if (c.getStatus() != InstallmentContractStatus.ACTIVE) {
            throw new BusinessException("Chỉ có thể thanh toán kỳ cho hợp đồng đang ở trạng thái Đang trả góp.");
        }
        InstallmentSchedule sch = schedules.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy kỳ trả góp."));
        if (!sch.getContractId().equals(c.getId())) {
            throw new ResourceNotFoundException("Không tìm thấy kỳ trả góp.");
        }
        if (sch.getStatus() == InstallmentScheduleStatus.PAID) {
            throw new BusinessException("Kỳ trả góp số " + sch.getInstallmentNo() + " đã được thanh toán.");
        }

        var cfg = props.getVnpay();
        return buildVnpayUrlForSchedule(c, sch, cfg, rawClientIp);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public String initiateCustomerDownPaymentVnpay(Long contractId, Long customerId, String rawClientIp) {
        OrderProperties props = orderProperties == null ? null : orderProperties.getIfAvailable();
        if (props == null || !props.isVnpaySandboxMode() || !props.getVnpay().isConfigured()) {
            throw new BusinessException("Hệ thống chưa cấu hình cổng thanh toán VNPAY Sandbox.");
        }
        String phone = verifiedCustomerPhone(customerId);
        InstallmentContract c = contracts.findByIdForUpdate(contractId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hợp đồng trả góp."));
        if (!phone.equals(c.getCustomerPhone())) {
            throw new ResourceNotFoundException("Không tìm thấy hợp đồng trả góp.");
        }
        if (c.getStatus() != InstallmentContractStatus.ACTIVE) {
            throw new BusinessException("Chỉ có thể đóng tiền trả trước khi hợp đồng đang ở trạng thái Đang trả góp.");
        }
        if (c.getDownPaymentAmount() == null || c.getDownPaymentAmount().signum() <= 0) {
            throw new BusinessException("Hợp đồng này không yêu cầu khoản trả trước.");
        }
        InstallmentSchedule dp = schedules.findByContractIdAndInstallmentNo(c.getId(), 0).orElseGet(() -> {
            InstallmentSchedule created = new InstallmentSchedule();
            created.setContractId(c.getId());
            created.setInstallmentNo(0);
            created.setDueDate(c.getCreatedAt() == null ? LocalDate.now(clock) : c.getCreatedAt().toLocalDate());
            created.setDueAmount(c.getDownPaymentAmount());
            created.setPaidAmount(BigDecimal.ZERO.setScale(2));
            created.setStatus(InstallmentScheduleStatus.PENDING);
            return schedules.saveAndFlush(created);
        });
        if (dp.getStatus() == InstallmentScheduleStatus.PAID) {
            throw new BusinessException("Khoản tiền trả trước của hợp đồng này đã được thanh toán.");
        }
        return buildVnpayUrlForSchedule(c, dp, props.getVnpay(), rawClientIp);
    }

    private String buildVnpayUrlForSchedule(InstallmentContract c, InstallmentSchedule sch,
                                            OrderProperties.Vnpay cfg, String rawClientIp) {
        LocalDateTime now = LocalDateTime.now(clock);
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase(Locale.ROOT);
        String txnRef = "INST-" + c.getId() + "-" + sch.getId() + "-" + suffix;
        String orderInfo = sch.getInstallmentNo() == 0
                ? "Thanh toan tra truoc HD " + c.getContractCode()
                : "Thanh toan ky " + sch.getInstallmentNo() + " tra gop " + c.getContractCode();

        Map<String, String> params = new LinkedHashMap<>();
        params.put("vnp_Version", "2.1.0");
        params.put("vnp_Command", "pay");
        params.put("vnp_TmnCode", cfg.getTmnCode());
        params.put("vnp_Amount", VnpayCrypto.toVnpayAmount(sch.getDueAmount()));
        params.put("vnp_CurrCode", "VND");
        params.put("vnp_TxnRef", txnRef);
        params.put("vnp_OrderInfo", orderInfo);
        params.put("vnp_OrderType", "other");
        params.put("vnp_Locale", "vn");
        params.put("vnp_ReturnUrl", deriveInstallmentReturnUrl(cfg.getReturnUrl()));
        params.put("vnp_IpAddr", sanitizeIp(rawClientIp));
        params.put("vnp_CreateDate", now.format(VNP_TIME));
        params.put("vnp_ExpireDate", now.plusMinutes(15).format(VNP_TIME));
        return VnpayCrypto.buildSignedPayUrl(VNPAY_PAY_URL, params, cfg.getHashSecret());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public InstallmentContractView completeCustomerVnpayReturn(Map<String, String> params, Long customerId) {
        OrderProperties props = orderProperties == null ? null : orderProperties.getIfAvailable();
        if (props == null || !props.isVnpaySandboxMode() || !props.getVnpay().isConfigured()) {
            throw new BusinessException("Hệ thống chưa bật cổng VNPAY Sandbox.");
        }
        var cfg = props.getVnpay();
        if (!VnpayCrypto.verifySignature(params, cfg.getHashSecret())
                || !cfg.getTmnCode().equals(params.get("vnp_TmnCode"))) {
            throw new BusinessException("Không xác minh được chữ ký kết quả từ VNPAY.");
        }
        String respCode = params.get("vnp_ResponseCode");
        String txnStatus = params.get("vnp_TransactionStatus");
        if (!"00".equals(respCode) || (txnStatus != null && !"00".equals(txnStatus))) {
            throw new BusinessException("Giao dịch thanh toán kỳ trả góp qua VNPAY chưa thành công (mã " + (respCode == null ? "ERR" : respCode) + ").");
        }
        String txnRef = params.get("vnp_TxnRef");
        if (txnRef == null || !txnRef.startsWith("INST-")) {
            throw new BusinessException("Mã tham chiếu giao dịch trả góp không hợp lệ.");
        }
        String[] parts = txnRef.split("-");
        if (parts.length < 4) {
            throw new BusinessException("Mã tham chiếu giao dịch trả góp không hợp lệ.");
        }
        long contractId;
        long scheduleId;
        try {
            contractId = Long.parseLong(parts[1]);
            scheduleId = Long.parseLong(parts[2]);
        } catch (NumberFormatException ex) {
            throw new BusinessException("Mã tham chiếu giao dịch trả góp không hợp lệ.");
        }

        String phone = verifiedCustomerPhone(customerId);
        InstallmentContract c = contracts.findByIdForUpdate(contractId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hợp đồng trả góp."));
        if (!phone.equals(c.getCustomerPhone())) {
            throw new ResourceNotFoundException("Không tìm thấy hợp đồng trả góp.");
        }
        InstallmentSchedule sch = schedules.findByIdForUpdate(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy kỳ trả góp."));
        if (!sch.getContractId().equals(c.getId())) {
            throw new BusinessException("Kỳ trả góp không thuộc hợp đồng này.");
        }
        var paidVnpAmount = VnpayCrypto.parseVnpayAmount(params.get("vnp_Amount"));
        if (paidVnpAmount.isEmpty() || paidVnpAmount.get().compareTo(sch.getDueAmount()) != 0) {
            throw new BusinessException("Số tiền thanh toán từ VNPAY không khớp số tiền kỳ trả góp.");
        }
        if (sch.getStatus() == InstallmentScheduleStatus.PAID) {
            return getContractViewById(c.getId());
        }
        if (c.getStatus() != InstallmentContractStatus.ACTIVE) {
            throw new BusinessException("Hợp đồng trả góp không còn ở trạng thái Đang trả góp.");
        }

        EmployeeRepository employeeRepo = employees == null ? null : employees.getIfAvailable();
        Long adminId = employeeRepo == null ? null
                : employeeRepo.findActiveAdmins(PageRequest.of(0, 1)).stream().findFirst().map(Employee::getId).orElse(null);

        LocalDateTime now = LocalDateTime.now(clock);
        String providerTxnNo = trimTo(params.get("vnp_TransactionNo"), 64);
        String payRef = trimTo("VNPAY-" + (providerTxnNo != null ? providerTxnNo : txnRef), 100);

        sch.setPaidAmount(sch.getDueAmount());
        sch.setStatus(InstallmentScheduleStatus.PAID);
        sch.setPaymentMethod("VNPAY");
        sch.setPaymentRef(payRef);
        sch.setPaidAt(now);
        sch.setCollectedBy(adminId);
        schedules.saveAndFlush(sch);

        if (sch.getInstallmentNo() > 0) {
            c.setPaidAmount(c.getPaidAmount().add(sch.getDueAmount()));
        }
        if (schedules.countByContractIdAndStatusNot(c.getId(), InstallmentScheduleStatus.PAID) == 0) {
            c.setStatus(InstallmentContractStatus.PAID_OFF);
        }
        c.setUpdatedAt(now);
        contracts.saveAndFlush(c);
        return getContractViewById(c.getId());
    }

    private String verifiedCustomerPhone(Long customerId) {
        if (customerId == null) {
            throw new BusinessException("Vui lòng đăng nhập tài khoản khách hàng.");
        }
        CustomerService customerSvc = customers == null ? null : customers.getIfAvailable();
        if (customerSvc == null) {
            throw new BusinessException("Hệ thống chưa sẵn sàng xử lý yêu cầu.");
        }
        var profile = customerSvc.get(customerId);
        if (profile == null || profile.phone() == null) {
            throw new BusinessException("Không tìm thấy thông tin tài khoản khách hàng.");
        }
        return com.dienmay.common.VietnamesePhone.normalize(profile.phone());
    }

    private static String deriveInstallmentReturnUrl(String orderReturnUrl) {
        if (orderReturnUrl == null || orderReturnUrl.isBlank()) {
            return "http://127.0.0.1:8081/account/installments/vnpay/return";
        }
        int idx = orderReturnUrl.indexOf("/checkout/");
        if (idx > 0) {
            return orderReturnUrl.substring(0, idx) + "/account/installments/vnpay/return";
        }
        return "http://127.0.0.1:8081/account/installments/vnpay/return";
    }

    private static String sanitizeIp(String rawIp) {
        if (rawIp == null || rawIp.isBlank()) return "127.0.0.1";
        String first = rawIp.split(",")[0].strip();
        return first.length() <= 45 ? first : "127.0.0.1";
    }

    private InstallmentContractView getContractViewById(Long contractId) {
        var row = jdbc.queryForMap(
                "SELECT c.*, b.name AS branch_name, p.name AS plan_name, p.provider_name "
                        + "FROM installment_contract c "
                        + "JOIN branch b ON b.id = c.branch_id "
                        + "JOIN installment_plan p ON p.id = c.plan_id WHERE c.id = ?",
                contractId);
        return mapContract(row, schedules.findAllByContractIdOrderByInstallmentNoAsc(contractId)
                .stream().map(this::scheduleView).toList());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public InstallmentContractView approveContract(Long contractId, SalesActor actor) {
        InstallmentContract c = contracts.findByIdForUpdate(contractId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hợp đồng trả góp."));
        access.requireAdmin(actor);
        if (c.getStatus() != InstallmentContractStatus.PENDING_APPROVAL) {
            throw new BusinessException("Hợp đồng không ở trạng thái chờ duyệt.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        c.setStatus(InstallmentContractStatus.ACTIVE);
        c.setApprovedBy(actor.employeeId());
        c.setApprovedAt(now);
        c.setUpdatedAt(now);
        contracts.saveAndFlush(c);
        return getContract(c.getId(), actor);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public InstallmentContractView rejectContract(Long contractId, String reason, SalesActor actor) {
        InstallmentContract c = contracts.findByIdForUpdate(contractId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hợp đồng trả góp."));
        access.requireAdmin(actor);
        if (c.getStatus() != InstallmentContractStatus.PENDING_APPROVAL) {
            throw new BusinessException("Hợp đồng không ở trạng thái chờ duyệt.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        c.setStatus(InstallmentContractStatus.REJECTED);
        c.setApprovedBy(actor.employeeId());
        c.setApprovedAt(now);
        c.setNote(trimTo(reason, 255));
        c.setUpdatedAt(now);
        contracts.saveAndFlush(c);
        return getContract(c.getId(), actor);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public InstallmentContractView collectInstallment(Long contractId, Long scheduleId, String method, String ref, SalesActor actor) {
        // Khóa hợp đồng TRƯỚC kỳ trả góp để chống thu trùng đồng thời
        InstallmentContract c = contracts.findByIdForUpdate(contractId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hợp đồng trả góp."));
        access.requireBranch(access.validate(actor), c.getBranchId());
        if (c.getStatus() != InstallmentContractStatus.ACTIVE) {
            throw new BusinessException("Chỉ được thu kỳ trả góp cho hợp đồng đang hiệu lực (ACTIVE).");
        }
        InstallmentSchedule sch = schedules.findByIdForUpdate(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy kỳ trả góp."));
        if (!sch.getContractId().equals(c.getId())) {
            throw new BusinessException("Kỳ trả góp không thuộc hợp đồng này.");
        }
        if (sch.getStatus() == InstallmentScheduleStatus.PAID) {
            throw new BusinessException("Kỳ trả góp số " + sch.getInstallmentNo() + " đã được thanh toán trước đó.");
        }
        String cleanMethod = method == null ? "CASH" : method.strip().toUpperCase(Locale.ROOT);
        if (!List.of("CASH", "TRANSFER", "CARD").contains(cleanMethod)) {
            throw new BusinessException("Phương thức thu kỳ trả góp chỉ hỗ trợ CASH, TRANSFER hoặc CARD.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        sch.setPaidAmount(sch.getDueAmount());
        sch.setStatus(InstallmentScheduleStatus.PAID);
        sch.setPaymentMethod(cleanMethod);
        sch.setPaymentRef(trimTo(ref, 100));
        sch.setPaidAt(now);
        sch.setCollectedBy(actor.employeeId());
        schedules.saveAndFlush(sch);

        if (sch.getInstallmentNo() > 0) {
            c.setPaidAmount(c.getPaidAmount().add(sch.getDueAmount()));
        }
        if (schedules.countByContractIdAndStatusNot(c.getId(), InstallmentScheduleStatus.PAID) == 0) {
            c.setStatus(InstallmentContractStatus.PAID_OFF);
        }
        c.setUpdatedAt(now);
        contracts.saveAndFlush(c);
        return getContract(c.getId(), actor);
    }

    @Transactional(readOnly = true)
    public InstallmentContractView getContract(Long contractId, SalesActor actor) {
        var row = jdbc.queryForMap(
                "SELECT c.*, b.name AS branch_name, p.name AS plan_name, p.provider_name "
                        + "FROM installment_contract c "
                        + "JOIN branch b ON b.id = c.branch_id "
                        + "JOIN installment_plan p ON p.id = c.plan_id WHERE c.id = ?",
                contractId);
        Long branchId = ((Number) row.get("branch_id")).longValue();
        access.requireBranch(access.validate(actor), branchId);
        return mapContract(row, schedules.findAllByContractIdOrderByInstallmentNoAsc(contractId)
                .stream().map(this::scheduleView).toList());
    }

    private InstallmentScheduleView scheduleView(InstallmentSchedule schedule) {
        return new InstallmentScheduleView(schedule.getId(), schedule.getInstallmentNo(), schedule.getDueDate(),
                schedule.getDueAmount(), schedule.getPaidAmount(), schedule.getStatus(),
                schedule.getPaymentMethod(), schedule.getPaymentRef(), schedule.getPaidAt());
    }

    @Transactional(readOnly = true)
    public List<InstallmentContractView> listContracts(SalesActor actor) {
        var employee = access.validate(actor);
        List<Object> args = new ArrayList<>();
        String where = "";
        if (!"ADMIN".equals(employee.getRole().getCode())) {
            where = " WHERE c.branch_id = ?";
            args.add(employee.getBranch().getId());
        }
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT c.*, b.name AS branch_name, p.name AS plan_name, p.provider_name "
                        + "FROM installment_contract c "
                        + "JOIN branch b ON b.id = c.branch_id "
                        + "JOIN installment_plan p ON p.id = c.plan_id"
                        + where + " ORDER BY c.created_at DESC, c.id DESC LIMIT 50",
                args.toArray());
        if (rows.isEmpty()) return List.of();
        List<Long> contractIds = rows.stream().map(row -> ((Number) row.get("id")).longValue()).toList();
        var byContract = schedules.findAllByContractIdInOrderByContractIdAscInstallmentNoAsc(contractIds)
                .stream().collect(groupingBy(InstallmentSchedule::getContractId, mapping(this::scheduleView, toList())));
        return rows.stream().map(row -> mapContract(row,
                byContract.getOrDefault(((Number) row.get("id")).longValue(), List.of()))).toList();
    }

    private InstallmentContractView mapContract(Map<String, Object> r, List<InstallmentScheduleView> sch) {
        BigDecimal totalPayable = (BigDecimal) r.get("total_payable");
        BigDecimal paid = (BigDecimal) r.get("paid_amount");
        BigDecimal remaining = totalPayable.subtract(paid).max(BigDecimal.ZERO);
        return new InstallmentContractView(
                ((Number) r.get("id")).longValue(),
                String.valueOf(r.get("contract_code")),
                ((Number) r.get("branch_id")).longValue(),
                String.valueOf(r.get("branch_name")),
                String.valueOf(r.get("plan_name")),
                String.valueOf(r.get("provider_name")),
                String.valueOf(r.get("customer_name")),
                String.valueOf(r.get("customer_phone")),
                r.get("id_card_last4") == null ? null : String.valueOf(r.get("id_card_last4")),
                (BigDecimal) r.get("principal_amount"),
                (BigDecimal) r.get("down_payment_amount"),
                (BigDecimal) r.get("financed_amount"),
                (BigDecimal) r.get("total_interest"),
                totalPayable, paid, remaining,
                ((Number) r.get("term_months")).intValue(),
                (BigDecimal) r.get("monthly_amount"),
                InstallmentContractStatus.valueOf(String.valueOf(r.get("status"))),
                r.get("note") == null ? null : String.valueOf(r.get("note")),
                toLdt(r.get("created_at")),
                toLdt(r.get("approved_at")),
                sch);
    }

    private LocalDateTime toLdt(Object raw) {
        if (raw == null) return null;
        if (raw instanceof LocalDateTime ldt) return ldt;
        if (raw instanceof java.sql.Timestamp ts) return ts.toLocalDateTime();
        return null;
    }

    private String trimTo(String raw, int max) {
        if (raw == null || raw.isBlank()) return null;
        String s = raw.strip();
        return s.length() <= max ? s : s.substring(0, max);
    }
}
