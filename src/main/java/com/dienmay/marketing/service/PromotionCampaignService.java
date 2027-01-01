package com.dienmay.marketing.service;

import com.dienmay.catalog.entity.Product;
import com.dienmay.catalog.entity.ProductStatus;
import com.dienmay.catalog.repository.ProductRepository;
import com.dienmay.common.exception.BusinessException;
import com.dienmay.common.exception.ResourceNotFoundException;
import com.dienmay.marketing.dto.ActiveDealView;
import com.dienmay.marketing.dto.CampaignForm;
import com.dienmay.marketing.dto.CampaignProductOption;
import com.dienmay.marketing.dto.CampaignView;
import com.dienmay.marketing.entity.ApprovalStatus;
import com.dienmay.marketing.entity.CampaignPlacement;
import com.dienmay.marketing.entity.PromotionCampaign;
import com.dienmay.marketing.repository.PromotionCampaignRepository;
import com.dienmay.organization.entity.Employee;
import com.dienmay.organization.repository.EmployeeRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class PromotionCampaignService {
    private final PromotionCampaignRepository campaigns;
    private final ProductRepository products;
    private final EmployeeRepository employees;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public PromotionCampaignService(PromotionCampaignRepository campaigns,
                                    ProductRepository products,
                                    EmployeeRepository employees,
                                    JdbcTemplate jdbc,
                                    ObjectProvider<Clock> clockProvider) {
        this.campaigns = campaigns;
        this.products = products;
        this.employees = employees;
        this.jdbc = jdbc;
        this.clock = clockProvider.getIfAvailable(Clock::systemDefaultZone);
    }

    public List<CampaignProductOption> productOptions() {
        return products.findAll().stream()
                .filter(p -> p.getStatus() == ProductStatus.ACTIVE)
                .map(p -> new CampaignProductOption(
                        p.getId(),
                        p.getSku(),
                        p.getName(),
                        p.getPrice(),
                        p.getCategory() != null ? p.getCategory().getId() : null,
                        p.getCategory() != null ? p.getCategory().getName() : "Khác"))
                .sorted(Comparator.comparing(CampaignProductOption::categoryName, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(CampaignProductOption::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /**
     * Chỉ ADMIN mới được thấy giá vốn tham chiếu (referenceCost) và biên lợi nhuận ước tính.
     */
    public List<CampaignView> list(ApprovalStatus status) {
        LocalDateTime now = LocalDateTime.now(clock);
        List<PromotionCampaign> rows = campaigns.findAllByOptionalStatus(status);
        Map<Long, BigDecimal> costs = loadReferenceCosts(rows);
        return rows.stream().map(c -> toView(c, now, costs.get(c.getProduct().getId()))).toList();
    }

    @Transactional
    public Long submit(CampaignForm form, Long actorId) {
        if (form == null) {
            throw new BusinessException("Thiếu thông tin chiến dịch khuyến mãi.");
        }
        String name = trim(form.getName());
        if (name == null || name.length() < 3 || name.length() > 140) {
            throw new BusinessException("Tên chiến dịch cần 3–140 ký tự.");
        }
        Long targetProductId = form.getProductId();
        if (targetProductId == null && form.getProductIds() != null && !form.getProductIds().isEmpty()) {
            targetProductId = form.getProductIds().stream().filter(Objects::nonNull).findFirst().orElse(null);
        }
        if (targetProductId == null) {
            throw new BusinessException("Vui lòng chọn sản phẩm áp dụng Flash Sale.");
        }
        Product product = products.findById(targetProductId)
                .filter(p -> p.getStatus() == ProductStatus.ACTIVE)
                .orElseThrow(() -> new BusinessException("Sản phẩm không tồn tại hoặc đã ngừng kinh doanh."));
        BigDecimal salePrice = computeSalePrice(product.getPrice(), form.getDiscountPercent(), form.getSalePrice());
        if (form.getQuotaLimit() < 1 || form.getQuotaLimit() > 10000) {
            throw new BusinessException("Số suất áp dụng phải từ 1 đến 10.000.");
        }
        LocalDateTime startsAt = parseDateTime(form.getStartsAt(), "Thời gian bắt đầu");
        LocalDateTime endsAt = parseDateTime(form.getEndsAt(), "Thời gian kết thúc");
        if (!endsAt.isAfter(startsAt)) {
            throw new BusinessException("Thời gian kết thúc phải sau thời gian bắt đầu.");
        }

        Employee creator = requireActiveAdmin(actorId);
        return saveCampaign(name, form.getPlacement(), product, salePrice, form.getQuotaLimit(),
                startsAt, endsAt, creator, false);
    }

    @Transactional
    public List<Long> submitBatch(CampaignForm form, Long actorId) {
        if (form == null) {
            throw new BusinessException("Thiếu thông tin chiến dịch khuyến mãi.");
        }
        String name = trim(form.getName());
        if (name == null || name.length() < 3 || name.length() > 140) {
            throw new BusinessException("Tên chiến dịch cần 3–140 ký tự.");
        }
        LinkedHashSet<Long> selectedIds = new LinkedHashSet<>();
        if (form.getProductIds() != null) {
            for (Long id : form.getProductIds()) {
                if (id != null) {
                    selectedIds.add(id);
                }
            }
        }
        if (selectedIds.isEmpty() && form.getProductId() != null) {
            selectedIds.add(form.getProductId());
        }
        if (selectedIds.isEmpty()) {
            throw new BusinessException("Vui lòng chọn ít nhất một sản phẩm áp dụng khuyến mãi.");
        }
        if (form.getQuotaLimit() < 1 || form.getQuotaLimit() > 10000) {
            throw new BusinessException("Số suất áp dụng phải từ 1 đến 10.000.");
        }
        LocalDateTime startsAt = parseDateTime(form.getStartsAt(), "Thời gian bắt đầu");
        LocalDateTime endsAt = parseDateTime(form.getEndsAt(), "Thời gian kết thúc");
        if (!endsAt.isAfter(startsAt)) {
            throw new BusinessException("Thời gian kết thúc phải sau thời gian bắt đầu.");
        }
        if (form.getDiscountPercent() == null && (selectedIds.size() > 1 || form.getSalePrice() == null)) {
            throw new BusinessException("Vui lòng nhập phần trăm giảm giá (1% – 90%).");
        }

        Employee creator = requireActiveAdmin(actorId);
        List<Long> createdIds = new ArrayList<>();
        for (Long productId : selectedIds) {
            Product product = products.findById(productId)
                    .filter(p -> p.getStatus() == ProductStatus.ACTIVE)
                    .orElseThrow(() -> new BusinessException("Có sản phẩm không tồn tại hoặc đã ngừng kinh doanh."));
            BigDecimal salePrice = computeSalePrice(product.getPrice(), form.getDiscountPercent(), form.getSalePrice());
            createdIds.add(saveCampaign(name, form.getPlacement(), product, salePrice, form.getQuotaLimit(),
                    startsAt, endsAt, creator, form.isAutoApprove()));
        }
        return createdIds;
    }

    private BigDecimal computeSalePrice(BigDecimal listPrice, Integer discountPercent, BigDecimal manualSalePrice) {
        if (listPrice == null || listPrice.signum() <= 0) {
            throw new BusinessException("Sản phẩm chưa có giá niêm yết hợp lệ.");
        }
        if (discountPercent != null) {
            if (discountPercent < 1 || discountPercent > 90) {
                throw new BusinessException("Phần trăm giảm giá phải từ 1% đến 90%.");
            }
            BigDecimal raw = listPrice.multiply(BigDecimal.valueOf(100 - discountPercent))
                    .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
            BigDecimal rounded = raw.divide(new BigDecimal("1000"), 0, RoundingMode.HALF_UP)
                    .multiply(new BigDecimal("1000"));
            if (rounded.compareTo(new BigDecimal("1000")) < 0) {
                rounded = raw.setScale(0, RoundingMode.HALF_UP);
            }
            if (rounded.compareTo(listPrice) >= 0) {
                rounded = listPrice.subtract(new BigDecimal("1000")).max(BigDecimal.ONE);
            }
            return rounded.setScale(2, RoundingMode.HALF_UP);
        }
        if (manualSalePrice == null || manualSalePrice.signum() <= 0 || manualSalePrice.compareTo(listPrice) >= 0) {
            throw new BusinessException("Giá Flash Sale phải lớn hơn 0 và thấp hơn giá niêm yết hiện tại.");
        }
        return manualSalePrice.setScale(0, RoundingMode.HALF_UP).setScale(2);
    }

    private Long saveCampaign(String name, CampaignPlacement placement, Product product,
                              BigDecimal salePrice, int quotaLimit, LocalDateTime startsAt,
                              LocalDateTime endsAt, Employee creator, boolean autoApprove) {
        LocalDateTime now = LocalDateTime.now(clock);
        PromotionCampaign c = new PromotionCampaign();
        c.setCode("TMP-" + UUID.randomUUID());
        c.setName(name);
        c.setPlacement(placement == null ? CampaignPlacement.FLASH_SALE : placement);
        c.setProduct(product);
        c.setSalePrice(salePrice);
        c.setQuotaLimit(quotaLimit);
        c.setUsedCount(0);
        c.setStartsAt(startsAt);
        c.setEndsAt(endsAt);
        if (autoApprove) {
            c.setStatus(ApprovalStatus.APPROVED);
            c.setApprovedBy(creator);
            c.setApprovedAt(now);
        } else {
            c.setStatus(ApprovalStatus.PENDING_APPROVAL);
        }
        c.setCreatedBy(creator);
        c.setCreatedAt(now);
        c.setUpdatedAt(now);
        c = campaigns.saveAndFlush(c);
        c.setCode("KM-" + now.toLocalDate().format(DateTimeFormatter.BASIC_ISO_DATE) + "-" + String.format(Locale.ROOT, "%05d", c.getId()));
        return campaigns.saveAndFlush(c).getId();
    }

    @Transactional
    public void approve(Long id, Long adminId) {
        Employee admin = requireActiveAdmin(adminId);
        PromotionCampaign c = campaigns.findForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chiến dịch khuyến mãi."));
        if (c.getStatus() != ApprovalStatus.PENDING_APPROVAL) {
            throw new BusinessException("Chỉ được phê duyệt chiến dịch đang Chờ duyệt.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        c.setStatus(ApprovalStatus.APPROVED);
        c.setApprovedBy(admin);
        c.setApprovedAt(now);
        c.setRejectionReason(null);
        c.setUpdatedAt(now);
        campaigns.saveAndFlush(c);
    }

    @Transactional
    public void reject(Long id, Long adminId, String reason) {
        Employee admin = requireActiveAdmin(adminId);
        String cleanReason = trim(reason);
        if (cleanReason == null || cleanReason.length() < 3) {
            throw new BusinessException("Vui lòng nhập lý do từ chối (tối thiểu 3 ký tự).");
        }
        PromotionCampaign c = campaigns.findForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chiến dịch khuyến mãi."));
        if (c.getStatus() != ApprovalStatus.PENDING_APPROVAL) {
            throw new BusinessException("Chỉ được từ chối chiến dịch đang Chờ duyệt.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        c.setStatus(ApprovalStatus.REJECTED);
        c.setApprovedBy(admin);
        c.setApprovedAt(now);
        c.setRejectionReason(cleanReason.length() > 255 ? cleanReason.substring(0, 255) : cleanReason);
        c.setUpdatedAt(now);
        campaigns.saveAndFlush(c);
    }

    @Transactional
    public void disable(Long id, Long adminId) {
        requireActiveAdmin(adminId);
        PromotionCampaign c = campaigns.findForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chiến dịch khuyến mãi."));
        if (c.getStatus() != ApprovalStatus.APPROVED) {
            throw new BusinessException("Chỉ có thể dừng chiến dịch đang được duyệt.");
        }
        c.setStatus(ApprovalStatus.DISABLED);
        c.setUpdatedAt(LocalDateTime.now(clock));
        campaigns.saveAndFlush(c);
    }

    public List<ActiveDealView> activeDealsByPlacement(CampaignPlacement placement) {
        LocalDateTime now = LocalDateTime.now(clock);
        Map<Long, ActiveDealView> bestPerProduct = new LinkedHashMap<>();
        for (PromotionCampaign c : campaigns.findLiveByPlacement(placement, now)) {
            ActiveDealView candidate = toActiveDeal(c);
            bestPerProduct.merge(c.getProduct().getId(), candidate,
                    (a, b) -> b.discountPercent() > a.discountPercent() ? b : a);
        }
        List<ActiveDealView> sorted = new ArrayList<>(bestPerProduct.values());
        // Giảm % sâu nhất lên đầu tiên để khách săn deal thấy ngay, sau đó ưu tiên sắp hết giờ.
        sorted.sort(Comparator.comparingInt(ActiveDealView::discountPercent).reversed()
                .thenComparing(ActiveDealView::endsAt));
        return sorted;
    }

    public List<ActiveDealView> upcomingDeals() {
        LocalDateTime now = LocalDateTime.now(clock);
        Map<Long, ActiveDealView> byProduct = new LinkedHashMap<>();
        for (PromotionCampaign c : campaigns.findUpcomingApproved(now)) {
            byProduct.putIfAbsent(c.getProduct().getId(), toActiveDeal(c));
        }
        return new ArrayList<>(byProduct.values());
    }

    public Map<Long, ActiveDealView> activeDealsMap(Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Map.of();
        }
        LocalDateTime now = LocalDateTime.now(clock);
        Map<Long, ActiveDealView> map = new LinkedHashMap<>();
        for (PromotionCampaign c : campaigns.findLiveByProductIds(productIds, now)) {
            map.putIfAbsent(c.getProduct().getId(), toActiveDeal(c));
        }
        return map;
    }

    public Optional<ActiveDealView> activeDealForProduct(Long productId) {
        if (productId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(activeDealsMap(List.of(productId)).get(productId));
    }

    /**
     * Tính đơn giá thực tế khi đặt hàng và khóa/trừ suất Flash Sale an toàn giao dịch.
     * Nếu không có chiến dịch đang chạy, trả về giá niêm yết gốc.
     */
    @Transactional
    public BigDecimal resolveOrderUnitPriceAndConsumeQuota(Long productId, String productName, BigDecimal listPrice, int quantity) {
        LocalDateTime now = LocalDateTime.now(clock);
        List<PromotionCampaign> live = campaigns.findLiveForUpdateByProductId(productId, now);
        if (live.isEmpty()) {
            return listPrice;
        }
        PromotionCampaign best = live.get(0);
        int remaining = Math.max(0, best.getQuotaLimit() - best.getUsedCount());
        if (remaining <= 0) {
            return listPrice;
        }
        if (quantity > remaining) {
            throw new BusinessException(productName + " chỉ còn " + remaining
                    + " suất giá khuyến mãi (" + best.getSalePrice().toPlainString() + "đ). Vui lòng giảm số lượng xuống tối đa "
                    + remaining + " món để hưởng giá ưu đãi.");
        }
        best.setUsedCount(best.getUsedCount() + quantity);
        best.setUpdatedAt(now);
        campaigns.saveAndFlush(best);
        return best.getSalePrice();
    }

    private ActiveDealView toActiveDeal(PromotionCampaign c) {
        BigDecimal listPrice = c.getProduct().getPrice();
        BigDecimal salePrice = c.getSalePrice();
        int pct = 0;
        if (listPrice != null && listPrice.signum() > 0 && salePrice != null && salePrice.compareTo(listPrice) < 0) {
            pct = listPrice.subtract(salePrice)
                    .multiply(new BigDecimal("100"))
                    .divide(listPrice, 0, RoundingMode.HALF_UP)
                    .intValue();
        }
        int remaining = Math.max(0, c.getQuotaLimit() - c.getUsedCount());
        return new ActiveDealView(
                c.getId(), c.getName(), c.getPlacement(), c.getProduct().getId(),
                listPrice, salePrice, Math.max(1, Math.min(99, pct)),
                c.getQuotaLimit(), c.getUsedCount(), remaining, c.getStartsAt(), c.getEndsAt()
        );
    }

    private Map<Long, BigDecimal> loadReferenceCosts(List<PromotionCampaign> rows) {
        if (rows.isEmpty()) {
            return Map.of();
        }
        Set<Long> productIds = new LinkedHashSet<>();
        for (PromotionCampaign c : rows) {
            productIds.add(c.getProduct().getId());
        }
        Map<Long, BigDecimal> result = new HashMap<>();
        String placeholders = String.join(",", Collections.nCopies(productIds.size(), "?"));
        Object[] args = productIds.toArray();

        // Ưu tiên giá vốn cao nhất của hàng Serial đang IN_STOCK để cảnh báo lỗ an toàn nhất.
        jdbc.query(
                "SELECT product_id, MAX(cost_price) AS ref_cost FROM serial_item "
                        + "WHERE status = 'IN_STOCK' AND product_id IN (" + placeholders + ") GROUP BY product_id",
                rs -> {
                    BigDecimal cost = rs.getBigDecimal("ref_cost");
                    if (cost != null) {
                        result.put(rs.getLong("product_id"), cost);
                    }
                },
                args
        );
        // Với hàng không Serial hoặc chưa có tồn IN_STOCK, lấy giá nhập bình quân từ phiếu nhập COMPLETED.
        jdbc.query(
                "SELECT gri.product_id, ROUND(AVG(gri.unit_cost), 0) AS ref_cost "
                        + "FROM goods_receipt_item gri JOIN goods_receipt gr ON gr.id = gri.receipt_id "
                        + "WHERE gr.status = 'COMPLETED' AND gri.product_id IN (" + placeholders + ") GROUP BY gri.product_id",
                rs -> {
                    long pid = rs.getLong("product_id");
                    BigDecimal cost = rs.getBigDecimal("ref_cost");
                    if (cost != null) {
                        result.putIfAbsent(pid, cost);
                    }
                },
                args
        );
        return result;
    }

    private CampaignView toView(PromotionCampaign c, LocalDateTime now, BigDecimal refCost) {
        boolean live = c.getStatus() == ApprovalStatus.APPROVED
                && !now.isBefore(c.getStartsAt()) && !now.isAfter(c.getEndsAt())
                && c.getUsedCount() < c.getQuotaLimit();
        BigDecimal visibleCost = refCost;
        BigDecimal margin = (visibleCost != null) ? c.getSalePrice().subtract(visibleCost) : null;
        boolean belowCost = (margin != null && margin.signum() < 0);
        return new CampaignView(
                c.getId(), c.getCode(), c.getName(), c.getPlacement(),
                c.getProduct().getId(), c.getProduct().getSku(), c.getProduct().getName(),
                c.getProduct().getPrice(), c.getSalePrice(),
                visibleCost, belowCost, margin,
                c.getQuotaLimit(), c.getUsedCount(), c.getStartsAt(), c.getEndsAt(),
                c.getStatus(), c.getCreatedBy().getFullName(),
                c.getApprovedBy() == null ? null : c.getApprovedBy().getFullName(),
                c.getApprovedAt(), c.getRejectionReason(), live
        );
    }

    private Employee requireActiveAdmin(Long adminId) {
        Employee e = employees.findById(adminId)
                .filter(Employee::isActive)
                .orElseThrow(() -> new AccessDeniedException("Tài khoản không còn hoạt động."));
        if (!"ADMIN".equals(e.getRole().getCode())) {
            throw new AccessDeniedException("Chỉ ADMIN mới được phê duyệt hoặc dừng chiến dịch.");
        }
        return e;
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
