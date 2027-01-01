package com.dienmay.inventory;

import com.dienmay.catalog.dto.ProductForm;
import com.dienmay.catalog.entity.SerialType;
import com.dienmay.catalog.service.ProductService;
import com.dienmay.common.exception.*;
import com.dienmay.inventory.dto.*;
import com.dienmay.inventory.security.InventoryActor;
import com.dienmay.inventory.service.*;
import com.dienmay.support.MySqlIntegrationTestBase;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.assertj.core.api.Assertions.*;

class ReceiptDraftLifecycleIT extends MySqlIntegrationTestBase {
    @Autowired JdbcTemplate jdbc;
    @Autowired ProductService productService;
    @Autowired GoodsReceiptService receiptService;
    @Autowired GoodsReceiptSeedService seedReceipts;
    @Autowired GoodsReceiptEvidenceService evidence;
    @Autowired StockService stockService;

    String prefix;
    long branchA, branchB, whA, whB, supplierId, categoryId, brandId;
    long accId, phoneId;
    final List<Long> createdReceipts = new ArrayList<>();

    long id(String sql, Object... args) { return jdbc.queryForObject(sql, Long.class, args); }

    @BeforeEach void setup() {
        prefix = "P2B" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
        jdbc.update("INSERT INTO branch(code,name,active) VALUES (?,?,true)", prefix + "A", prefix + " Branch A");
        jdbc.update("INSERT INTO branch(code,name,active) VALUES (?,?,true)", prefix + "B", prefix + " Branch B");
        branchA = id("SELECT id FROM branch WHERE code=?", prefix + "A");
        branchB = id("SELECT id FROM branch WHERE code=?", prefix + "B");
        jdbc.update("INSERT INTO employee(branch_id,role_id,username,password_hash,full_name) SELECT ?,id,?,'hash','WH A' FROM role WHERE code='WAREHOUSE'", branchA, prefix + "WHA");
        jdbc.update("INSERT INTO employee(branch_id,role_id,username,password_hash,full_name) SELECT ?,id,?,'hash','WH B' FROM role WHERE code='WAREHOUSE'", branchB, prefix + "WHB");
        whA = id("SELECT id FROM employee WHERE username=?", prefix + "WHA");
        whB = id("SELECT id FROM employee WHERE username=?", prefix + "WHB");
        jdbc.update("INSERT INTO supplier(name,active) VALUES (?,true)", prefix + " Supplier");
        supplierId = id("SELECT id FROM supplier WHERE name=?", prefix + " Supplier");
        jdbc.update("INSERT INTO category(name) VALUES (?)", prefix + "Cat");
        categoryId = id("SELECT id FROM category WHERE name=?", prefix + "Cat");
        jdbc.update("INSERT INTO brand(name) VALUES (?)", prefix + "Brand");
        brandId = id("SELECT id FROM brand WHERE name=?", prefix + "Brand");

        ProductForm f1 = new ProductForm();
        f1.setSku(prefix + "-ACC"); f1.setName("Phụ kiện 2B"); f1.setCategoryId(categoryId); f1.setBrandId(brandId);
        f1.setPrice(new BigDecimal("250000")); f1.setWarrantyMonths(6); f1.setTracksSerial(false);
        accId = productService.create(f1).getId();

        ProductForm f2 = new ProductForm();
        f2.setSku(prefix + "-PHN"); f2.setName("Điện thoại 2B"); f2.setCategoryId(categoryId); f2.setBrandId(brandId);
        f2.setPrice(new BigDecimal("12000000")); f2.setWarrantyMonths(12); f2.setTracksSerial(true); f2.setSerialType(SerialType.IMEI);
        phoneId = productService.create(f2).getId();
    }

    @AfterEach void cleanup() {
        for (Long rid : createdReceipts) {
            jdbc.update("DELETE FROM goods_receipt_signature WHERE receipt_id=?", rid);
            jdbc.update("DELETE FROM goods_receipt_attachment WHERE receipt_id=?", rid);
            jdbc.update("DELETE FROM goods_receipt_audit_log WHERE receipt_id=?", rid);
            jdbc.update("DELETE FROM serial_history WHERE ref_id=? AND ref_type='GOODS_RECEIPT'", rid);
            jdbc.update("DELETE FROM serial_item WHERE receipt_id=?", rid);
            jdbc.update("DELETE FROM goods_receipt_item WHERE receipt_id=?", rid);
            jdbc.update("DELETE FROM goods_receipt WHERE id=?", rid);
        }
        jdbc.update("DELETE FROM stock_movement WHERE product_id IN (?,?)", accId, phoneId);
        jdbc.update("DELETE FROM stock_quantity WHERE product_id IN (?,?)", accId, phoneId);
        jdbc.update("DELETE FROM product WHERE id IN (?,?)", accId, phoneId);
        jdbc.update("DELETE FROM supplier WHERE id=?", supplierId);
        jdbc.update("DELETE FROM employee WHERE id IN (?,?)", whA, whB);
        jdbc.update("DELETE FROM branch WHERE id IN (?,?)", branchA, branchB);
        jdbc.update("DELETE FROM category WHERE id=?", categoryId);
        jdbc.update("DELETE FROM brand WHERE id=?", brandId);
    }

    private InventoryActor actorA() { return new InventoryActor(whA, branchA, Set.of("ROLE_WAREHOUSE")); }
    private InventoryActor actorB() { return new InventoryActor(whB, branchB, Set.of("ROLE_WAREHOUSE")); }

    private GoodsReceiptForm draftForm(int accQty, String imeiText) {
        GoodsReceiptForm form = new GoodsReceiptForm();
        form.setBranchId(branchA);
        form.setSupplierId(supplierId);
        form.setNote("Nháp 2B");
        List<ReceiptLineForm> lines = new ArrayList<>();
        ReceiptLineForm l1 = new ReceiptLineForm();
        l1.setProductId(accId); l1.setQuantity(String.valueOf(accQty)); l1.setUnitCost("120000");
        lines.add(l1);
        if (imeiText != null) {
            ReceiptLineForm l2 = new ReceiptLineForm();
            l2.setProductId(phoneId); l2.setUnitCost("9000000"); l2.setSerialText(imeiText);
            lines.add(l2);
        }
        form.setLines(lines);
        return form;
    }

    private void confirmDelivery(Long rid) {
        var detail = receiptService.getById(rid, actorA());
        var photo = new org.springframework.mock.web.MockMultipartFile("file", "hang.png", "image/png", ReceiptTestEvidence.png(true));
        evidence.uploadAttachment(rid, "PHOTO", photo, null, actorA());
        for (String role : List.of("DELIVERER", "RECEIVER")) {
            evidence.saveSignature(rid, role, "Bên giao", ReceiptTestEvidence.dataUrl(true),
                detail.receipt().version(), detail.contentHash(), actorA());
        }
    }

    @Test void draft_lifecycle_versioning_idempotency_and_audit() {
        // 1. Lưu nháp: tuyệt đối không tăng tồn kho, không tạo serial_item hay stock_movement
        Long rid = receiptService.saveDraft(draftForm(3, "490154203237518\n356938035643809"), actorA());
        createdReceipts.add(rid);
        assertThat(stockService.getAvailableQuantity(branchA, accId)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM serial_item WHERE receipt_id=?", Long.class, rid)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM stock_movement WHERE ref_id=? AND ref_type='GOODS_RECEIPT'", Long.class, rid)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM goods_receipt_draft_serial ds JOIN goods_receipt_item ri ON ds.receipt_item_id=ri.id WHERE ri.receipt_id=?", Long.class, rid)).isEqualTo(2L);

        ReceiptDetail detailDraft = receiptService.getById(rid, actorA());
        assertThat(detailDraft.receipt().status()).isEqualTo("DRAFT");
        assertThat(detailDraft.auditLogs()).hasSize(1);
        assertThat(detailDraft.auditLogs().getFirst().action()).isEqualTo("CREATE_DRAFT");
        Long v0 = detailDraft.receipt().version();

        // 2. Mở lại & cập nhật nháp (tăng SL phụ kiện 3 -> 5)
        ReceiptDraftEditView loaded = receiptService.loadDraftForm(rid, actorA());
        assertThat(loaded.form().getLines()).hasSize(2);
        receiptService.updateDraft(rid, draftForm(5, "490154203237518\n356938035643809"), v0, actorA());
        assertThat(stockService.getAvailableQuantity(branchA, accId)).isZero();

        ReceiptDetail detailUpdated = receiptService.getById(rid, actorA());
        Long v1 = detailUpdated.receipt().version();
        assertThat(v1).isGreaterThan(v0);

        // 3. Stale version bị chặn cả ở update và complete
        assertThatThrownBy(() -> receiptService.updateDraft(rid, draftForm(6, null), v0, actorA()))
            .isInstanceOf(BusinessException.class).hasMessageContaining("phiên bản");
        assertThatThrownBy(() -> receiptService.completeDraft(rid, v0, "tok-stale", actorA()))
            .isInstanceOf(BusinessException.class).hasMessageContaining("thay đổi");

        // 4. Hoàn tất phiếu nháp với completeToken
        assertThatThrownBy(() -> receiptService.completeDraft(rid, v1, "not-ready", actorA()))
            .isInstanceOf(BusinessException.class).hasMessageContaining("ảnh giao nhận", "chữ ký bên giao", "chữ ký bên nhận");
        assertThat(stockService.getAvailableQuantity(branchA, accId)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM serial_item WHERE receipt_id=?", Long.class, rid)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM stock_movement WHERE ref_id=? AND ref_type='GOODS_RECEIPT'", Long.class, rid)).isZero();
        confirmDelivery(rid);
        String token = "tok-" + UUID.randomUUID();
        receiptService.completeDraft(rid, v1, token, actorA());
        assertThat(stockService.getAvailableQuantity(branchA, accId)).isEqualTo(5);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM serial_item WHERE receipt_id=? AND status='IN_STOCK'", Long.class, rid)).isEqualTo(2L);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM goods_receipt_draft_serial ds JOIN goods_receipt_item ri ON ds.receipt_item_id=ri.id WHERE ri.receipt_id=?", Long.class, rid)).isZero();

        // 5. Retry cùng completeToken là idempotent (không tăng tồn lần 2)
        receiptService.completeDraft(rid, v1, token, actorA());
        assertThat(stockService.getAvailableQuantity(branchA, accId)).isEqualTo(5);

        // 6. Hoàn tất lại với token khác bị từ chối
        assertThatThrownBy(() -> receiptService.completeDraft(rid, v1, "tok-other", actorA()))
            .isInstanceOf(BusinessException.class).hasMessageContaining("hoàn tất");
        assertThat(stockService.getAvailableQuantity(branchA, accId)).isEqualTo(5);

        ReceiptDetail finalDetail = receiptService.getById(rid, actorA());
        assertThat(finalDetail.receipt().status()).isEqualTo("COMPLETED");
        assertThat(finalDetail.auditLogs().stream().map(ReceiptAuditView::action)).contains("CREATE_DRAFT", "UPDATE_DRAFT", "COMPLETE");
    }

    @Test void cancelDraft_crossBranch_and_serialConflictOnCompletion() {
        Long rid = receiptService.saveDraft(draftForm(4, null), actorA());
        createdReceipts.add(rid);
        Long v0 = receiptService.getById(rid, actorA()).receipt().version();

        // Cross-branch isolation: WH B nhận 404
        assertThatThrownBy(() -> receiptService.loadDraftForm(rid, actorB())).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> receiptService.completeDraft(rid, v0, "tok-b", actorB())).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> receiptService.cancelDraft(rid, v0, "hủy trái nhánh", actorB())).isInstanceOf(ResourceNotFoundException.class);

        // Hủy thiếu lý do bị chặn
        assertThatThrownBy(() -> receiptService.cancelDraft(rid, v0, "   ", actorA())).isInstanceOf(BusinessException.class);

        // Hủy hợp lệ -> không tăng tồn, chặn complete sau hủy
        receiptService.cancelDraft(rid, v0, "Hủy đợt nhập thử nghiệm", actorA());
        assertThat(receiptService.getById(rid, actorA()).receipt().status()).isEqualTo("CANCELLED");
        assertThat(stockService.getAvailableQuantity(branchA, accId)).isZero();
        assertThatThrownBy(() -> receiptService.completeDraft(rid, v0, "tok-after-cancel", actorA()))
            .isInstanceOf(BusinessException.class).hasMessageContaining("hủy");

        // Serial đã bị phiếu khác nhập trước khi hoàn tất nháp -> rollback nguyên tử, giữ DRAFT
        Long draftWithImei = receiptService.saveDraft(draftForm(1, "490154203237518"), actorA());
        createdReceipts.add(draftWithImei);
        Long vDup = receiptService.getById(draftWithImei, actorA()).receipt().version();
        Long otherCompleted = seedReceipts.create(draftForm(1, "490154203237518"), actorA());
        createdReceipts.add(otherCompleted);
        assertThatThrownBy(() -> receiptService.completeDraft(draftWithImei, vDup, "tok-dup", actorA()))
            .isInstanceOf(ReceiptValidationException.class);
        assertThat(receiptService.getById(draftWithImei, actorA()).receipt().status()).isEqualTo("DRAFT");
        assertThat(stockService.getAvailableQuantity(branchA, accId)).isEqualTo(1); // chỉ có 1 từ otherCompleted
    }

    @Test void rc02_expectedVersion_mandatory_staleRejected_and_idempotencyRespectsRbac() {
        Long rid = receiptService.saveDraft(draftForm(2, null), actorA());
        createdReceipts.add(rid);
        Long v0 = receiptService.getById(rid, actorA()).receipt().version();
        long initialAuditCount = jdbc.queryForObject("SELECT COUNT(*) FROM goods_receipt_audit_log WHERE receipt_id=?", Long.class, rid);

        // 1. Update/Complete/Cancel thiếu expectedVersion đều bị từ chối, không tăng tồn hay ghi audit sai
        assertThatThrownBy(() -> receiptService.updateDraft(rid, draftForm(9, null), null, actorA()))
            .isInstanceOf(BusinessException.class).hasMessageContaining("expectedVersion");
        assertThatThrownBy(() -> receiptService.completeDraft(rid, null, "tok-null", actorA()))
            .isInstanceOf(BusinessException.class).hasMessageContaining("expectedVersion");
        assertThatThrownBy(() -> receiptService.cancelDraft(rid, null, "Lý do hợp lệ", actorA()))
            .isInstanceOf(BusinessException.class).hasMessageContaining("expectedVersion");
        assertThat(stockService.getAvailableQuantity(branchA, accId)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM goods_receipt_audit_log WHERE receipt_id=?", Long.class, rid)).isEqualTo(initialAuditCount);

        // 2. Hai người mở cùng phiếu (v0); người A lưu trước (SL=4) -> v1; người B gửi v0 (SL=9) bị từ chối ConflictException
        receiptService.updateDraft(rid, draftForm(4, null), v0, actorA());
        Long v1 = receiptService.getById(rid, actorA()).receipt().version();
        assertThat(v1).isGreaterThan(v0);
        long auditAfterA = jdbc.queryForObject("SELECT COUNT(*) FROM goods_receipt_audit_log WHERE receipt_id=?", Long.class, rid);

        assertThatThrownBy(() -> receiptService.updateDraft(rid, draftForm(9, null), v0, actorA()))
            .isInstanceOf(ConflictException.class).hasMessageContaining("phiên bản");
        assertThatThrownBy(() -> receiptService.completeDraft(rid, v0, "tok-stale", actorA()))
            .isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> receiptService.cancelDraft(rid, v0, "Hủy stale", actorA()))
            .isInstanceOf(ConflictException.class);
        // Dữ liệu của A (SL=4) còn nguyên, không tăng tồn, không phát sinh audit log
        assertThat(receiptService.getById(rid, actorA()).items().getFirst().quantity()).isEqualTo(4);
        assertThat(stockService.getAvailableQuantity(branchA, accId)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM goods_receipt_audit_log WHERE receipt_id=?", Long.class, rid)).isEqualTo(auditAfterA);

        // 3. Hoàn tất hợp lệ với completeToken; retry hợp lệ (cùng quyền, cùng chi nhánh, cùng token, v1) là idempotent
        String tok = "tok-rc02-" + UUID.randomUUID();
        confirmDelivery(rid);
        receiptService.completeDraft(rid, v1, tok, actorA());
        assertThat(stockService.getAvailableQuantity(branchA, accId)).isEqualTo(4);
        receiptService.completeDraft(rid, v1, tok, actorA());
        assertThat(stockService.getAvailableQuantity(branchA, accId)).isEqualTo(4);

        // 4. Retry dùng cùng token nhưng khác chi nhánh (actorB) bị chặn 404 (không bypass RBAC/branch)
        assertThatThrownBy(() -> receiptService.completeDraft(rid, v1, tok, actorB()))
            .isInstanceOf(ResourceNotFoundException.class);
        // Retry dùng cùng token nhưng thiếu expectedVersion bị chặn
        assertThatThrownBy(() -> receiptService.completeDraft(rid, null, tok, actorA()))
            .isInstanceOf(BusinessException.class);
        // Dùng lại token đã dùng cho phiếu khác bị chặn
        Long rid2 = receiptService.saveDraft(draftForm(1, null), actorA());
        createdReceipts.add(rid2);
        Long v2 = receiptService.getById(rid2, actorA()).receipt().version();
        assertThatThrownBy(() -> receiptService.completeDraft(rid2, v2, tok, actorA()))
            .isInstanceOf(BusinessException.class).hasMessageContaining("completeToken");
        assertThat(stockService.getAvailableQuantity(branchA, accId)).isEqualTo(4);
    }

    @Test void concurrentCompletion_twoThreads_onlyPostsInventoryOnce() throws Exception {
        Long rid = receiptService.saveDraft(draftForm(7, null), actorA());
        createdReceipts.add(rid);
        confirmDelivery(rid);
        Long v0 = receiptService.getById(rid, actorA()).receipt().version();

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger();
        AtomicInteger failures = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            for (int i = 0; i < 2; i++) {
                final String tok = "concurrent-tok-" + i;
                pool.submit(() -> {
                    ready.countDown();
                    try {
                        go.await(5, TimeUnit.SECONDS);
                        receiptService.completeDraft(rid, v0, tok, actorA());
                        successes.incrementAndGet();
                    } catch (Throwable t) {
                        failures.incrementAndGet();
                    }
                });
            }
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            go.countDown();
            pool.shutdown();
            assertThat(pool.awaitTermination(15, TimeUnit.SECONDS)).isTrue();
        } finally {
            pool.shutdownNow();
        }

        assertThat(successes.get()).isEqualTo(1);
        assertThat(failures.get()).isEqualTo(1);
        assertThat(stockService.getAvailableQuantity(branchA, accId)).isEqualTo(7);
        assertThat(receiptService.getById(rid, actorA()).receipt().status()).isEqualTo("COMPLETED");
    }
}
