package com.dienmay.demo;

import com.dienmay.catalog.entity.Product;
import com.dienmay.catalog.entity.ProductStatus;
import com.dienmay.catalog.repository.ProductRepository;
import com.dienmay.marketing.entity.ApprovalStatus;
import com.dienmay.marketing.entity.CampaignPlacement;
import com.dienmay.marketing.entity.DiscountType;
import com.dienmay.marketing.entity.PromotionCampaign;
import com.dienmay.marketing.entity.Voucher;
import com.dienmay.marketing.repository.PromotionCampaignRepository;
import com.dienmay.marketing.repository.VoucherRepository;
import com.dienmay.organization.entity.Employee;
import com.dienmay.organization.repository.EmployeeRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Nạp sẵn một số chương trình Flash Sale, Giảm 50% Đồ Gia Dụng và Voucher đang hoạt động
 * để trang chủ và trang quản trị Marketing có dữ liệu thực tế ngay khi khởi động demo.
 */
@Component
@Profile("demo & !prod & !dev & !test & !perf")
public class DemoPromotions {
    private record DealSpec(String sku, String campaignName, CampaignPlacement placement,
                            int discountPercent, int quotaLimit, int usedCount) {}

    private static final List<DealSpec> DEFAULT_DEALS = List.of(
            // Nhóm Giảm sốc đến 50% Đồ Gia Dụng & Phụ kiện
            new DealSpec("DEMO-KITCHEN-01", "Giảm sốc 50% Đồ Gia Dụng", CampaignPlacement.FLASH_SALE, 48, 50, 12),
            new DealSpec("DEMO-KITCHEN-03", "Giảm sốc 50% Đồ Gia Dụng", CampaignPlacement.FLASH_SALE, 46, 40, 15),
            new DealSpec("DEMO-KITCHEN-07", "Giảm sốc 50% Đồ Gia Dụng", CampaignPlacement.FLASH_SALE, 50, 60, 21),
            new DealSpec("DEMO-KITCHEN-08", "Giảm sốc 50% Đồ Gia Dụng", CampaignPlacement.FLASH_SALE, 50, 50, 18),
            new DealSpec("DEMO-VACUUM-01", "Giảm sốc 50% Đồ Gia Dụng", CampaignPlacement.FLASH_SALE, 45, 30, 9),
            new DealSpec("DEMO-VACUUM-06", "Giảm sốc 50% Đồ Gia Dụng", CampaignPlacement.FLASH_SALE, 52, 40, 14),
            new DealSpec("DEMO-VACUUM-07", "Giảm sốc 50% Đồ Gia Dụng", CampaignPlacement.FLASH_SALE, 50, 35, 11),
            new DealSpec("DEMO-ACCESSORY-06", "Phụ kiện giá chạm sàn -50%", CampaignPlacement.FLASH_SALE, 50, 100, 34),
            // Nhóm Flash Sale Điện tử - Điện lạnh - Công nghệ
            new DealSpec("DEMO-TV-01", "Flash Sale Tivi & Điện lạnh", CampaignPlacement.FLASH_SALE, 20, 20, 6),
            new DealSpec("DEMO-TV-06", "Flash Sale Tivi & Điện lạnh", CampaignPlacement.FLASH_SALE, 31, 15, 5),
            new DealSpec("DEMO-FRIDGE-02", "Flash Sale Tivi & Điện lạnh", CampaignPlacement.FLASH_SALE, 20, 10, 3),
            new DealSpec("DEMO-FRIDGE-03", "Flash Sale Tivi & Điện lạnh", CampaignPlacement.FLASH_SALE, 19, 10, 4),
            new DealSpec("DEMO-WASHER-01", "Flash Sale Tivi & Điện lạnh", CampaignPlacement.FLASH_SALE, 19, 12, 4),
            new DealSpec("DEMO-AC-01", "Flash Sale Tivi & Điện lạnh", CampaignPlacement.FLASH_SALE, 18, 15, 4),
            new DealSpec("DEMO-PHONE-01", "Flash Sale Công nghệ cuối tuần", CampaignPlacement.FLASH_SALE, 18, 20, 7),
            new DealSpec("DEMO-LAPTOP-01", "Flash Sale Công nghệ cuối tuần", CampaignPlacement.FLASH_SALE, 15, 15, 4),
            new DealSpec("DEMO-AUDIO-01", "Flash Sale Âm thanh giải trí", CampaignPlacement.FLASH_SALE, 28, 25, 9),
            // Nhóm Deal Đẹp Có Hạn
            new DealSpec("DEMO-TV-08", "Deal đẹp có hạn Tivi cao cấp", CampaignPlacement.HOT_DEAL, 25, 10, 3),
            new DealSpec("DEMO-FRIDGE-05", "Deal đẹp có hạn Tủ lạnh Inverter", CampaignPlacement.HOT_DEAL, 22, 10, 2),
            new DealSpec("DEMO-WASHER-06", "Deal đẹp có hạn Máy giặt sấy", CampaignPlacement.HOT_DEAL, 24, 12, 4),
            new DealSpec("DEMO-AC-05", "Deal đẹp có hạn Điều hòa Inverter", CampaignPlacement.HOT_DEAL, 20, 10, 3),
            new DealSpec("DEMO-PHONE-04", "Deal đẹp có hạn Smartphone", CampaignPlacement.HOT_DEAL, 16, 15, 5),
            new DealSpec("DEMO-LAPTOP-05", "Deal đẹp có hạn Laptop văn phòng", CampaignPlacement.HOT_DEAL, 18, 12, 3)
    );

    private final ProductRepository products;
    private final PromotionCampaignRepository campaigns;
    private final VoucherRepository vouchers;
    private final EmployeeRepository employees;
    private final JdbcTemplate jdbc;

    public DemoPromotions(ProductRepository products,
                          PromotionCampaignRepository campaigns,
                          VoucherRepository vouchers,
                          EmployeeRepository employees,
                          JdbcTemplate jdbc) {
        this.products = products;
        this.campaigns = campaigns;
        this.vouchers = vouchers;
        this.employees = employees;
        this.jdbc = jdbc;
    }

    @Transactional
    public long seedDefaults() {
        Employee admin = employees.findWithRoleAndBranchByUsername("admin").orElse(null);
        if (admin == null) {
            return 0;
        }
        LocalDateTime now = LocalDateTime.now().withNano(0);
        LocalDateTime startsAt = now.minusDays(1);
        LocalDateTime endsAt = now.plusDays(45);

        long created = 0;
        if (campaigns.count() == 0) {
            Map<String, Product> bySku = new LinkedHashMap<>();
            for (Product p : products.findAll()) {
                if (p.getStatus() == ProductStatus.ACTIVE && p.getSku() != null) {
                    bySku.put(p.getSku(), p);
                }
            }
            for (DealSpec spec : DEFAULT_DEALS) {
                Product product = bySku.get(spec.sku());
                if (product == null || product.getPrice() == null || product.getPrice().signum() <= 0) {
                    continue;
                }
                BigDecimal salePrice = computeRoundedSalePrice(product.getPrice(), spec.discountPercent());
                PromotionCampaign c = new PromotionCampaign();
                c.setCode("TMP-" + UUID.randomUUID());
                c.setName(spec.campaignName());
                c.setPlacement(spec.placement());
                c.setProduct(product);
                c.setSalePrice(salePrice);
                c.setQuotaLimit(spec.quotaLimit());
                c.setUsedCount(spec.usedCount());
                c.setStartsAt(startsAt);
                c.setEndsAt(endsAt);
                c.setStatus(ApprovalStatus.APPROVED);
                c.setCreatedBy(admin);
                c.setApprovedBy(admin);
                c.setApprovedAt(now);
                c.setCreatedAt(now);
                c.setUpdatedAt(now);
                c = campaigns.saveAndFlush(c);
                c.setCode("KM-" + now.toLocalDate().format(DateTimeFormatter.BASIC_ISO_DATE) + "-"
                        + String.format(Locale.ROOT, "%05d", c.getId()));
                campaigns.saveAndFlush(c);
                created++;
            }
        }

        created += ensureVoucher("TGDM500K",
                "Giảm ngay 500.000đ đơn từ 5 triệu",
                "Áp dụng cho tất cả đơn hàng điện máy, tivi, tủ lạnh, máy giặt từ 5.000.000đ.",
                DiscountType.FIXED_AMOUNT, new BigDecimal("500000.00"), null,
                new BigDecimal("5000000.00"), 200, startsAt, endsAt, admin, now);

        created += ensureVoucher("GIADUNG50",
                "Giảm thêm 10% Đồ Gia Dụng (tối đa 300K)",
                "Cộng dồn ưu đãi mua online cho đơn gia dụng từ 1.000.000đ.",
                DiscountType.PERCENT, new BigDecimal("10.00"), new BigDecimal("300000.00"),
                new BigDecimal("1000000.00"), 300, startsAt, endsAt, admin, now);

        return created;
    }

    @Transactional
    public long rebrandToTheGioiDienMay() {
        long changed = jdbc.update(
                "UPDATE hero_banner SET subtitle = REPLACE(subtitle, 'NHATNAM500K', 'TGDM500K') WHERE subtitle LIKE '%NHATNAM500K%'");
        Employee admin = employees.findWithRoleAndBranchByUsername("admin").orElse(null);
        if (admin != null) {
            LocalDateTime now = LocalDateTime.now().withNano(0);
            changed += ensureVoucher("TGDM500K",
                    "Giảm ngay 500.000đ đơn từ 5 triệu",
                    "Áp dụng cho tất cả đơn hàng điện máy, tivi, tủ lạnh, máy giặt từ 5.000.000đ.",
                    DiscountType.FIXED_AMOUNT, new BigDecimal("500000.00"), null,
                    new BigDecimal("5000000.00"), 200, now.minusDays(1), now.plusDays(45), admin, now);
        }
        return changed;
    }

    private long ensureVoucher(String code, String name, String description, DiscountType type,
                               BigDecimal value, BigDecimal maxDiscount, BigDecimal minOrder,
                               int usageLimit, LocalDateTime startsAt, LocalDateTime endsAt,
                               Employee admin, LocalDateTime now) {
        if (vouchers.existsByCode(code)) {
            return 0;
        }
        Voucher v = new Voucher();
        v.setCode(code);
        v.setName(name);
        v.setDescription(description);
        v.setDiscountType(type);
        v.setDiscountValue(value);
        v.setMaxDiscountAmount(maxDiscount);
        v.setMinOrderAmount(minOrder);
        v.setUsageLimit(usageLimit);
        v.setUsedCount(0);
        v.setStartsAt(startsAt);
        v.setEndsAt(endsAt);
        v.setStatus(ApprovalStatus.APPROVED);
        v.setCreatedBy(admin);
        v.setApprovedBy(admin);
        v.setApprovedAt(now);
        v.setCreatedAt(now);
        v.setUpdatedAt(now);
        vouchers.saveAndFlush(v);
        return 1;
    }

    private BigDecimal computeRoundedSalePrice(BigDecimal listPrice, int discountPercent) {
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
}
