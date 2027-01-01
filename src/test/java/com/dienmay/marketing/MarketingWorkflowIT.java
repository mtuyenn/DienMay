package com.dienmay.marketing;

import com.dienmay.common.exception.BusinessException;
import com.dienmay.marketing.dto.CampaignForm;
import com.dienmay.marketing.dto.VoucherForm;
import com.dienmay.marketing.entity.ApprovalStatus;
import com.dienmay.marketing.entity.DiscountType;
import com.dienmay.marketing.service.PromotionCampaignService;
import com.dienmay.marketing.service.VoucherService;
import com.dienmay.support.MySqlIntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;

@Transactional
class MarketingWorkflowIT extends MySqlIntegrationTestBase {
    @Autowired VoucherService vouchers;
    @Autowired PromotionCampaignService campaigns;
    @Autowired JdbcTemplate jdbc;

    private long createEmployee(String roleCode, long branchId) {
        String username = "u_" + roleCode.toLowerCase() + "_" + UUID.randomUUID().toString().substring(0, 8);
        Long roleId = jdbc.queryForObject("SELECT id FROM role WHERE code = ?", Long.class, roleCode);
        jdbc.update("INSERT INTO employee(username, password_hash, full_name, role_id, branch_id, active) VALUES (?, 'hash', ?, ?, ?, 1)",
                username, "NV " + roleCode, roleId, branchId);
        return jdbc.queryForObject("SELECT id FROM employee WHERE username = ?", Long.class, username);
    }

    private long ensureBranch() {
        String code = "BR-" + UUID.randomUUID().toString().substring(0, 6);
        jdbc.update("INSERT INTO branch(code, name, address, phone, active) VALUES (?, 'CN Test', 'HN', '0900000001', 1)", code);
        return jdbc.queryForObject("SELECT id FROM branch WHERE code = ?", Long.class, code);
    }

    @Test
    void voucherAdminCreatesAndApproves_redeemsAtomicallyAndEnforcesLimits() {
        long branchId = ensureBranch();
        long staffId = createEmployee("STAFF", branchId);
        long adminId = createEmployee("ADMIN", branchId);

        String code = "MKT" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        VoucherForm form = new VoucherForm();
        form.setCode(code);
        form.setName("Ưu đãi kiểm thử 500K");
        form.setDiscountType(DiscountType.FIXED_AMOUNT);
        form.setDiscountValue(new BigDecimal("500000"));
        form.setMinOrderAmount(new BigDecimal("3000000"));
        form.setUsageLimit(1);
        form.setStartsAt(LocalDateTime.now().minusHours(1).withNano(0).toString());
        form.setEndsAt(LocalDateTime.now().plusDays(2).withNano(0).toString());

        Long voucherId = vouchers.submit(form, adminId);
        assertThat(vouchers.preview(code, new BigDecimal("5000000")).valid()).isFalse();

        // Nhân viên không có quyền phê duyệt.
        assertThatThrownBy(() -> vouchers.approve(voucherId, staffId))
                .isInstanceOf(AccessDeniedException.class);

        // ADMIN phê duyệt -> voucher có hiệu lực ngay.
        vouchers.approve(voucherId, adminId);
        var preview = vouchers.preview(code, new BigDecimal("5000000"));
        assertThat(preview.valid()).isTrue();
        assertThat(preview.discountAmount()).isEqualByComparingTo("500000.00");
        assertThat(preview.finalTotal()).isEqualByComparingTo("4500000.00");

        // Áp dụng thành công lần 1 (đạt usageLimit = 1).
        BigDecimal discount = vouchers.redeemForOrder(code, new BigDecimal("5000000"));
        assertThat(discount).isEqualByComparingTo("500000.00");

        // Lần 2 vượt giới hạn lượt dùng -> bị từ chối.
        assertThatThrownBy(() -> vouchers.redeemForOrder(code, new BigDecimal("5000000")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("hết lượt");
    }

    @Test
    void campaignCostAudit_belowCostSalePrice_flaggedForAdminOnly() {
        long branchId = ensureBranch();
        long staffId = createEmployee("STAFF", branchId);
        long adminId = createEmployee("ADMIN", branchId);

        String suffix = UUID.randomUUID().toString().substring(0, 6);
        jdbc.update("INSERT INTO category(name) VALUES (?)", "Cat-" + suffix);
        long catId = jdbc.queryForObject("SELECT id FROM category WHERE name = ?", Long.class, "Cat-" + suffix);
        jdbc.update("INSERT INTO brand(name) VALUES (?)", "Brand-" + suffix);
        long brandId = jdbc.queryForObject("SELECT id FROM brand WHERE name = ?", Long.class, "Brand-" + suffix);
        jdbc.update("INSERT INTO product(sku, name, category_id, brand_id, price, warranty_months, tracks_serial, serial_type, status) VALUES (?, 'Tivi Test', ?, ?, 20000000, 24, 1, 'GENERIC', 'ACTIVE')",
                "SKU-" + suffix, catId, brandId);
        long productId = jdbc.queryForObject("SELECT id FROM product WHERE sku = ?", Long.class, "SKU-" + suffix);
        jdbc.update("INSERT INTO supplier(name, phone, address, active) VALUES (?, '0900000002', 'HN', 1)", "NCC-" + suffix);
        long supplierId = jdbc.queryForObject("SELECT id FROM supplier WHERE name = ?", Long.class, "NCC-" + suffix);
        jdbc.update("INSERT INTO goods_receipt(code, supplier_id, branch_id, created_by, status) VALUES (?, ?, ?, ?, 'COMPLETED')",
                "PN-" + suffix, supplierId, branchId, adminId);
        long receiptId = jdbc.queryForObject("SELECT id FROM goods_receipt WHERE code = ?", Long.class, "PN-" + suffix);
        jdbc.update("INSERT INTO serial_item(product_id, branch_id, receipt_id, serial_no, status, cost_price) VALUES (?, ?, ?, ?, 'IN_STOCK', 16000000)",
                productId, branchId, receiptId, "SER-" + suffix);

        CampaignForm form = new CampaignForm();
        form.setName("Flash Sale Tivi lỗ nhẹ");
        form.setProductId(productId);
        form.setSalePrice(new BigDecimal("15000000"));
        form.setQuotaLimit(10);
        form.setStartsAt(LocalDateTime.now().minusHours(1).withNano(0).toString());
        form.setEndsAt(LocalDateTime.now().plusDays(1).withNano(0).toString());

        assertThatThrownBy(() -> campaigns.submit(form, staffId))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        Long cid = campaigns.submit(form, adminId);
        var adminView = campaigns.list(ApprovalStatus.PENDING_APPROVAL).stream()
                .filter(c -> c.id().equals(cid)).findFirst().orElseThrow();
        assertThat(adminView.referenceCost()).isEqualByComparingTo("16000000.00");
        assertThat(adminView.belowCost()).isTrue();
        assertThat(adminView.estimatedMargin()).isEqualByComparingTo("-1000000.00");

        // Admin duyệt -> lên live FLASH_SALE, áp giá 15tr và trừ suất an toàn.
        campaigns.approve(cid, adminId);
        var liveDeals = campaigns.activeDealsByPlacement(com.dienmay.marketing.entity.CampaignPlacement.FLASH_SALE);
        assertThat(liveDeals).anyMatch(d -> d.productId().equals(productId) && d.remainingQuota() == 10);

        BigDecimal charged = campaigns.resolveOrderUnitPriceAndConsumeQuota(productId, "Tivi Test", new BigDecimal("20000000"), 4);
        assertThat(charged).isEqualByComparingTo("15000000.00");
        assertThat(campaigns.activeDealForProduct(productId).orElseThrow().remainingQuota()).isEqualTo(6);

        // Đặt vượt quá số suất còn lại (7 > 6) -> báo lỗi rõ ràng.
        assertThatThrownBy(() -> campaigns.resolveOrderUnitPriceAndConsumeQuota(productId, "Tivi Test", new BigDecimal("20000000"), 7))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("chỉ còn 6 suất");

        // Đặt hết 6 suất còn lại -> lượt sau tự quay về giá niêm yết 20tr.
        assertThat(campaigns.resolveOrderUnitPriceAndConsumeQuota(productId, "Tivi Test", new BigDecimal("20000000"), 6))
                .isEqualByComparingTo("15000000.00");
        assertThat(campaigns.resolveOrderUnitPriceAndConsumeQuota(productId, "Tivi Test", new BigDecimal("20000000"), 1))
                .isEqualByComparingTo("20000000.00");
    }
}
