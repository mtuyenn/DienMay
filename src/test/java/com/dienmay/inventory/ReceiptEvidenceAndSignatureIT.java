package com.dienmay.inventory;

import com.dienmay.catalog.dto.ProductForm;
import com.dienmay.catalog.service.ProductService;
import com.dienmay.common.exception.*;
import com.dienmay.inventory.dto.*;
import com.dienmay.inventory.security.InventoryActor;
import com.dienmay.inventory.service.*;
import com.dienmay.support.MySqlIntegrationTestBase;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import static org.assertj.core.api.Assertions.*;

class ReceiptEvidenceAndSignatureIT extends MySqlIntegrationTestBase {
    @Autowired JdbcTemplate jdbc;
    @Autowired ProductService productService;
    @Autowired GoodsReceiptService receiptService;
    @Autowired GoodsReceiptEvidenceService evidenceService;
    @Autowired PrivateEvidenceStorage privateStorage;

    // Minimal valid 1x1 PNG bytes
    private static final byte[] TINY_PNG = Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=");
    private static final String SIGNATURE_DATA_URL = ReceiptTestEvidence.dataUrl(true);
    private static final byte[] TINY_PDF = "%PDF-1.4\n1 0 obj<<>>endobj\ntrailer<<>>\n%%EOF".getBytes(StandardCharsets.US_ASCII);

    String prefix;
    long branchA, branchB, whA, whB, supplierId, categoryId, brandId, productId;
    final List<Long> createdReceipts = new ArrayList<>();

    long id(String sql, Object... args) { return jdbc.queryForObject(sql, Long.class, args); }

    @BeforeEach void setup() {
        prefix = "P2C" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
        jdbc.update("INSERT INTO branch(code,name,active) VALUES (?,?,true)", prefix + "A", prefix + " Branch A");
        jdbc.update("INSERT INTO branch(code,name,active) VALUES (?,?,true)", prefix + "B", prefix + " Branch B");
        branchA = id("SELECT id FROM branch WHERE code=?", prefix + "A");
        branchB = id("SELECT id FROM branch WHERE code=?", prefix + "B");
        jdbc.update("INSERT INTO employee(branch_id,role_id,username,password_hash,full_name) SELECT ?,id,?,'hash','WH 2C A' FROM role WHERE code='WAREHOUSE'", branchA, prefix + "WHA");
        jdbc.update("INSERT INTO employee(branch_id,role_id,username,password_hash,full_name) SELECT ?,id,?,'hash','WH 2C B' FROM role WHERE code='WAREHOUSE'", branchB, prefix + "WHB");
        whA = id("SELECT id FROM employee WHERE username=?", prefix + "WHA");
        whB = id("SELECT id FROM employee WHERE username=?", prefix + "WHB");
        jdbc.update("INSERT INTO supplier(name,active) VALUES (?,true)", prefix + " Supplier");
        supplierId = id("SELECT id FROM supplier WHERE name=?", prefix + " Supplier");
        jdbc.update("INSERT INTO category(name) VALUES (?)", prefix + "Cat");
        categoryId = id("SELECT id FROM category WHERE name=?", prefix + "Cat");
        jdbc.update("INSERT INTO brand(name) VALUES (?)", prefix + "Brand");
        brandId = id("SELECT id FROM brand WHERE name=?", prefix + "Brand");

        ProductForm f = new ProductForm();
        f.setSku(prefix + "-ACC"); f.setName("Phụ kiện 2C"); f.setCategoryId(categoryId); f.setBrandId(brandId);
        f.setPrice(new BigDecimal("190000")); f.setWarrantyMonths(6); f.setTracksSerial(false);
        productId = productService.create(f).getId();
    }

    @AfterEach void cleanup() {
        for (Long rid : createdReceipts) {
            jdbc.update("DELETE FROM goods_receipt_signature WHERE receipt_id=?", rid);
            jdbc.update("DELETE FROM goods_receipt_attachment WHERE receipt_id=?", rid);
            jdbc.update("DELETE FROM goods_receipt_audit_log WHERE receipt_id=?", rid);
            jdbc.update("DELETE FROM goods_receipt_item WHERE receipt_id=?", rid);
            jdbc.update("DELETE FROM goods_receipt WHERE id=?", rid);
        }
        jdbc.update("DELETE FROM stock_movement WHERE product_id=?", productId);
        jdbc.update("DELETE FROM stock_quantity WHERE product_id=?", productId);
        jdbc.update("DELETE FROM product WHERE id=?", productId);
        jdbc.update("DELETE FROM supplier WHERE id=?", supplierId);
        jdbc.update("DELETE FROM employee WHERE id IN (?,?)", whA, whB);
        jdbc.update("DELETE FROM branch WHERE id IN (?,?)", branchA, branchB);
        jdbc.update("DELETE FROM category WHERE id=?", categoryId);
        jdbc.update("DELETE FROM brand WHERE id=?", brandId);
    }

    private InventoryActor actorA() { return new InventoryActor(whA, branchA, Set.of("ROLE_WAREHOUSE")); }
    private InventoryActor actorB() { return new InventoryActor(whB, branchB, Set.of("ROLE_WAREHOUSE")); }

    private GoodsReceiptForm form(int qty) {
        GoodsReceiptForm form = new GoodsReceiptForm();
        form.setBranchId(branchA); form.setSupplierId(supplierId); form.setNote("Chứng từ 2C");
        ReceiptLineForm l = new ReceiptLineForm();
        l.setProductId(productId); l.setQuantity(String.valueOf(qty)); l.setUnitCost("100000");
        form.setLines(List.of(l));
        return form;
    }

    @Test void attachments_security_magicBytes_idor_and_pathTraversal() {
        Long rid = receiptService.saveDraft(form(3), actorA());
        createdReceipts.add(rid);

        // 1. Upload PNG & PDF hợp lệ
        var pngFile = new MockMultipartFile("file", "kien-hang.png", "image/png", TINY_PNG);
        Long pngId = evidenceService.uploadAttachment(rid, "PHOTO", pngFile, "Nguyên seal", actorA());
        var pdfFile = new MockMultipartFile("file", "hoa-don-ncc.pdf", "application/pdf", TINY_PDF);
        Long pdfId = evidenceService.uploadAttachment(rid, "DOCUMENT", pdfFile, "Hóa đơn NCC", actorA());

        assertThat(evidenceService.listAttachments(rid, actorA())).hasSize(2);
        var loadedPng = evidenceService.loadAttachmentContent(rid, pngId, actorA());
        assertThat(loadedPng.contentType()).isEqualTo("image/png");
        assertThat(loadedPng.bytes()).isEqualTo(TINY_PNG);
        assertThat(evidenceService.loadAttachmentContent(rid, pdfId, actorA()).contentType()).isEqualTo("application/pdf");

        // 2. Chặn giả mạo file HTML/SVG/Script dù đặt tên .jpg
        var spoofedHtml = new MockMultipartFile("file", "evil.jpg", "image/jpeg", "<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8));
        assertThatThrownBy(() -> evidenceService.uploadAttachment(rid, "PHOTO", spoofedHtml, null, actorA()))
            .isInstanceOf(BusinessException.class).hasMessageContaining("nội dung thực tế");
        var spoofedSvg = new MockMultipartFile("file", "x.png", "image/png", "<svg onload=alert(1)></svg>".getBytes(StandardCharsets.UTF_8));
        assertThatThrownBy(() -> evidenceService.uploadAttachment(rid, "DOCUMENT", spoofedSvg, null, actorA()))
            .isInstanceOf(BusinessException.class);
        // Chặn PDF khi chọn loại PHOTO
        assertThatThrownBy(() -> evidenceService.uploadAttachment(rid, "PHOTO", pdfFile, null, actorA()))
            .isInstanceOf(BusinessException.class);
        // Chặn file vượt 5MB
        byte[] huge = new byte[(int) PrivateEvidenceStorage.MAX_ATTACHMENT_BYTES + 10];
        System.arraycopy(TINY_PNG, 0, huge, 0, TINY_PNG.length);
        var tooBig = new MockMultipartFile("file", "big.png", "image/png", huge);
        assertThatThrownBy(() -> evidenceService.uploadAttachment(rid, "PHOTO", tooBig, null, actorA()))
            .isInstanceOf(BusinessException.class).hasMessageContaining("5MB");

        // 3. Chặn path traversal trực tiếp ở PrivateEvidenceStorage
        assertThatThrownBy(() -> privateStorage.read("../uploads/secret.png")).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> privateStorage.read("/etc/passwd")).isInstanceOf(BusinessException.class);

        // 4. Chặn cross-branch IDOR (WH Branch B -> 404)
        assertThatThrownBy(() -> evidenceService.listAttachments(rid, actorB())).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> evidenceService.loadAttachmentContent(rid, pngId, actorB())).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> evidenceService.deleteAttachment(rid, pngId, actorB())).isInstanceOf(ResourceNotFoundException.class);

        // 5. Xóa đính kèm trên DRAFT thành công
        evidenceService.deleteAttachment(rid, pngId, actorA());
        assertThat(evidenceService.listAttachments(rid, actorA())).hasSize(1);
    }

    @Test void signatures_boundToContentHash_invalidatedOnEdit_andLockedAfterComplete() {
        Long rid = receiptService.saveDraft(form(3), actorA());
        createdReceipts.add(rid);
        ReceiptDetail d0 = receiptService.getById(rid, actorA());
        Long v0 = d0.receipt().version();
        String h0 = d0.contentHash();

        // 1. Ký 2 bên trên DRAFT (kèm expectedVersion + expectedContentHash)
        var pdf = new MockMultipartFile("file", "bien-ban.pdf", "application/pdf", TINY_PDF);
        Long attachmentId = evidenceService.uploadAttachment(rid, "DOCUMENT", pdf, null, actorA());
        assertThatThrownBy(() -> evidenceService.saveSignature(rid, "DELIVERER", "Bên giao", ReceiptTestEvidence.dataUrl(false), v0, h0, actorA()))
            .isInstanceOf(BusinessException.class).hasMessageContaining("Chữ ký trống");
        assertThat(evidenceService.listSignatures(rid, actorA())).isEmpty();
        Long delivSigId = evidenceService.saveSignature(rid, "DELIVERER", "Nguyễn Văn Giao", SIGNATURE_DATA_URL, v0, h0, actorA());
        Long recvSigId = evidenceService.saveSignature(rid, "RECEIVER", "Tên bị bỏ qua", SIGNATURE_DATA_URL, v0, h0, actorA());

        var sigs = evidenceService.listSignatures(rid, actorA());
        assertThat(sigs).hasSize(2);
        assertThat(sigs).allMatch(GoodsReceiptEvidenceService.SignatureView::valid);
        var recvSig = sigs.stream().filter(s -> "RECEIVER".equals(s.signerRole())).findFirst().orElseThrow();
        assertThat(recvSig.signerName()).isEqualTo("WH 2C A"); // Gắn đúng tên tài khoản đăng nhập!
        assertThat(evidenceService.loadSignatureContent(rid, delivSigId, actorA()).bytes()).isEqualTo(ReceiptTestEvidence.png(true));

        // Cross-branch IDOR bị chặn 404
        assertThatThrownBy(() -> evidenceService.loadSignatureContent(rid, recvSigId, actorB())).isInstanceOf(ResourceNotFoundException.class);

        // 2. Sửa nội dung phiếu nháp (SL 3 -> 6) -> content_hash đổi -> tự động vô hiệu hóa chữ ký cũ!
        receiptService.updateDraft(rid, form(6), v0, actorA());
        var sigsAfterEdit = evidenceService.listSignatures(rid, actorA());
        assertThat(sigsAfterEdit).hasSize(2);
        assertThat(sigsAfterEdit).noneMatch(GoodsReceiptEvidenceService.SignatureView::valid);
        assertThat(sigsAfterEdit).allMatch(s -> s.invalidatedAt() != null);

        // 3. Ký lại hợp lệ cho nội dung mới -> hoàn tất phiếu -> khóa cứng không cho upload/ký thêm
        ReceiptDetail d1 = receiptService.getById(rid, actorA());
        Long v1 = d1.receipt().version();
        String h1 = d1.contentHash();
        assertThatThrownBy(() -> receiptService.completeDraft(rid, v1, "tok-2c-complete", actorA()))
            .isInstanceOf(BusinessException.class).hasMessageContaining("chữ ký bên giao", "chữ ký bên nhận");
        evidenceService.saveSignature(rid, "DELIVERER", "Nguyễn Văn Giao", SIGNATURE_DATA_URL, v1, h1, actorA());
        assertThatThrownBy(() -> receiptService.completeDraft(rid, v1, "tok-2c-complete", actorA()))
            .isInstanceOf(BusinessException.class).hasMessageContaining("chữ ký bên nhận");
        evidenceService.saveSignature(rid, "RECEIVER", null, SIGNATURE_DATA_URL, v1, h1, actorA());
        evidenceService.deleteAttachment(rid, attachmentId, actorA());
        assertThatThrownBy(() -> receiptService.completeDraft(rid, v1, "tok-2c-complete", actorA()))
            .isInstanceOf(BusinessException.class).hasMessageContaining("ảnh giao nhận hoặc chứng từ NCC");
        assertThat(receiptService.getById(rid, actorA()).receipt().status()).isEqualTo("DRAFT");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM stock_movement WHERE product_id=?", Long.class, productId)).isZero();
        evidenceService.uploadAttachment(rid, "DOCUMENT", pdf, null, actorA());
        receiptService.completeDraft(rid, v1, "tok-2c-complete", actorA());

        ReceiptDetail dDone = receiptService.getById(rid, actorA());
        assertThat(dDone.receipt().status()).isEqualTo("COMPLETED");
        assertThat(evidenceService.listSignatures(rid, actorA()).stream().filter(GoodsReceiptEvidenceService.SignatureView::valid))
            .extracting(GoodsReceiptEvidenceService.SignatureView::signerRole).containsExactlyInAnyOrder("DELIVERER", "RECEIVER");
        assertThatThrownBy(() -> evidenceService.saveSignature(rid, "RECEIVER", null, SIGNATURE_DATA_URL, dDone.receipt().version(), dDone.contentHash(), actorA()))
            .isInstanceOf(ConflictException.class).hasMessageContaining("Nháp");
        var pngFile = new MockMultipartFile("file", "after.png", "image/png", TINY_PNG);
        assertThatThrownBy(() -> evidenceService.uploadAttachment(rid, "PHOTO", pngFile, null, actorA()))
            .isInstanceOf(BusinessException.class).hasMessageContaining("Nháp");
    }

    @Test void rc03_staleSignatureRejected_noOrphanFile_and_concurrentSignVsEditSafe() throws Exception {
        Long rid = receiptService.saveDraft(form(3), actorA());
        createdReceipts.add(rid);
        ReceiptDetail d0 = receiptService.getById(rid, actorA());
        Long v0 = d0.receipt().version();
        String h0 = d0.contentHash();

        // Thiếu version / thiếu hash / hash giả mạo -> bị từ chối và KHÔNG tạo file chữ ký mồ côi
        long filesBefore = countSigFiles(rid);
        assertThatThrownBy(() -> evidenceService.saveSignature(rid, "DELIVERER", "A", SIGNATURE_DATA_URL, null, h0, actorA()))
            .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> evidenceService.saveSignature(rid, "DELIVERER", "A", SIGNATURE_DATA_URL, v0, null, actorA()))
            .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> evidenceService.saveSignature(rid, "DELIVERER", "A", SIGNATURE_DATA_URL, v0, "a".repeat(64), actorA()))
            .isInstanceOf(ConflictException.class);
        assertThat(countSigFiles(rid)).isEqualTo(filesBefore);

        // Kịch bản A: Người A mở v0/h0; người B sửa sang v1/h1; người A ký v0/h0 -> bị từ chối 409, 0 file mồ côi
        receiptService.updateDraft(rid, form(5), v0, actorA());
        ReceiptDetail d1 = receiptService.getById(rid, actorA());
        assertThat(d1.receipt().version()).isGreaterThan(v0);
        assertThat(d1.contentHash()).isNotEqualTo(h0);

        assertThatThrownBy(() -> evidenceService.saveSignature(rid, "DELIVERER", "Người A", SIGNATURE_DATA_URL, v0, h0, actorA()))
            .isInstanceOf(ConflictException.class).hasMessageContaining("thay đổi");
        assertThat(evidenceService.listSignatures(rid, actorA())).isEmpty();
        assertThat(countSigFiles(rid)).isEqualTo(filesBefore);

        // Kịch bản B: Người A tải lại v1/h1 và ký lại -> thành công, gắn đúng v1/h1
        Long sigId = evidenceService.saveSignature(rid, "DELIVERER", "Người A", SIGNATURE_DATA_URL, d1.receipt().version(), d1.contentHash(), actorA());
        assertThat(sigId).isNotNull();
        var sigsB = evidenceService.listSignatures(rid, actorA());
        assertThat(sigsB).hasSize(1);
        assertThat(sigsB.getFirst().valid()).isTrue();
        assertThat(sigsB.getFirst().contentHash()).isEqualTo(d1.contentHash());
        assertThat(sigsB.getFirst().receiptVersion()).isEqualTo(d1.receipt().version());

        // Kịch bản D: Ký (v1/h1) và Sửa (v1 -> v2) chạy đồng thời -> không bao giờ tồn tại chữ ký hợp lệ gắn sai nội dung v2
        java.util.concurrent.CountDownLatch ready = new java.util.concurrent.CountDownLatch(2);
        java.util.concurrent.CountDownLatch go = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            pool.submit(() -> {
                ready.countDown();
                try { go.await(5, java.util.concurrent.TimeUnit.SECONDS); evidenceService.saveSignature(rid, "RECEIVER", null, SIGNATURE_DATA_URL, d1.receipt().version(), d1.contentHash(), actorA()); } catch (Throwable ignored) {}
            });
            pool.submit(() -> {
                ready.countDown();
                try { go.await(5, java.util.concurrent.TimeUnit.SECONDS); receiptService.updateDraft(rid, form(8), d1.receipt().version(), actorA()); } catch (Throwable ignored) {}
            });
            assertThat(ready.await(5, java.util.concurrent.TimeUnit.SECONDS)).isTrue();
            go.countDown();
            pool.shutdown();
            assertThat(pool.awaitTermination(15, java.util.concurrent.TimeUnit.SECONDS)).isTrue();
        } finally {
            pool.shutdownNow();
        }
        ReceiptDetail d2 = receiptService.getById(rid, actorA());
        var sigsAfterRace = evidenceService.listSignatures(rid, actorA());
        assertThat(sigsAfterRace.stream().filter(GoodsReceiptEvidenceService.SignatureView::valid))
            .noneMatch(s -> s.contentHash().equals(d2.contentHash()));

        // Phiếu đã hủy -> từ chối ký, không tạo file mồ côi
        long filesBeforeCancel = countSigFiles(rid);
        receiptService.cancelDraft(rid, d2.receipt().version(), "Hủy kiểm thử RC-03", actorA());
        ReceiptDetail dCancelled = receiptService.getById(rid, actorA());
        assertThatThrownBy(() -> evidenceService.saveSignature(rid, "RECEIVER", null, SIGNATURE_DATA_URL, dCancelled.receipt().version(), dCancelled.contentHash(), actorA()))
            .isInstanceOf(ConflictException.class);
        assertThat(countSigFiles(rid)).isEqualTo(filesBeforeCancel);
    }

    private long countSigFiles(Long receiptId) throws Exception {
        java.nio.file.Path dir = privateStorage.getRoot().resolve("signatures").resolve(String.valueOf(receiptId));
        if (!java.nio.file.Files.exists(dir)) return 0L;
        try (var s = java.nio.file.Files.list(dir)) { return s.count(); }
    }
}
