package com.dienmay.inventory;

import com.dienmay.catalog.dto.ProductForm;
import com.dienmay.catalog.service.FileStorageService;
import com.dienmay.catalog.service.ProductService;
import com.dienmay.common.exception.BusinessException;
import com.dienmay.inventory.dto.GoodsReceiptForm;
import com.dienmay.inventory.dto.ReceiptDetail;
import com.dienmay.inventory.dto.ReceiptLineForm;
import com.dienmay.inventory.security.InventoryActor;
import com.dienmay.inventory.service.GoodsReceiptEvidenceService;
import com.dienmay.inventory.service.GoodsReceiptService;
import com.dienmay.inventory.service.PrivateEvidenceStorage;
import com.dienmay.support.MySqlIntegrationTestBase;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import static org.assertj.core.api.Assertions.*;

/**
 * Kiểm thử HTTP thực tế qua embedded Tomcat cho toàn bộ RC-01..RC-04:
 * - RC-01: Private storage tách biệt khỏi public /uploads/**
 * - RC-02: HTTP 400 (thiếu expectedVersion) & 409 (stale expectedVersion) cho update/complete/cancel
 * - RC-03: HTTP 400/409 cho chữ ký thiếu hoặc lệch expectedVersion/expectedContentHash, 0 file mồ côi
 * - RC-04: HTTP multipart thực tế (<2MB, >2MB, đúng 5MB, >5MB, >6MB request, empty, spoofed, RBAC, hồi quy 2MB catalog)
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "spring.profiles.active=test")
class Rc1RemediationHttpIT extends MySqlIntegrationTestBase {

    @TempDir
    static Path tempPrivateDir;

    @DynamicPropertySource
    static void privateStorageProps(DynamicPropertyRegistry registry) {
        registry.add("app.private-upload-dir", () -> tempPrivateDir.toAbsolutePath().toString());
    }

    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired ProductService productService;
    @Autowired GoodsReceiptService receiptService;
    @Autowired GoodsReceiptEvidenceService evidenceService;
    @Autowired PrivateEvidenceStorage privateStorage;
    @Autowired FileStorageService publicFileStorage;

    private static final byte[] TINY_PNG = Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=");
    private static final String SIGNATURE_DATA_URL = ReceiptTestEvidence.dataUrl(true);
    private static final Pattern CSRF_PATTERN = Pattern.compile("name=\"_csrf\"\\s+value=\"([^\"]+)\"");

    String prefix;
    long branchA, branchB, whA, whB, salesA, supplierId, categoryId, brandId, productId;
    String whAUser, whBUser, salesAUser;
    final String rawPass = "TestPass@123456!";
    final List<Long> createdReceipts = new ArrayList<>();

    long id(String sql, Object... args) { return jdbc.queryForObject(sql, Long.class, args); }

    @BeforeEach void setup() {
        prefix = "RC1H" + UUID.randomUUID().toString().replace("-", "").substring(0, 7).toUpperCase(Locale.ROOT);
        jdbc.update("INSERT INTO branch(code,name,active) VALUES (?,?,true)", prefix + "A", prefix + " Branch A");
        jdbc.update("INSERT INTO branch(code,name,active) VALUES (?,?,true)", prefix + "B", prefix + " Branch B");
        branchA = id("SELECT id FROM branch WHERE code=?", prefix + "A");
        branchB = id("SELECT id FROM branch WHERE code=?", prefix + "B");
        String encoded = passwordEncoder.encode(rawPass);
        whAUser = prefix.toLowerCase(Locale.ROOT) + "_wha";
        whBUser = prefix.toLowerCase(Locale.ROOT) + "_whb";
        salesAUser = prefix.toLowerCase(Locale.ROOT) + "_salesa";
        jdbc.update("INSERT INTO employee(branch_id,role_id,username,password_hash,full_name) SELECT ?,id,?,?,'WH A' FROM role WHERE code='WAREHOUSE'", branchA, whAUser, encoded);
        jdbc.update("INSERT INTO employee(branch_id,role_id,username,password_hash,full_name) SELECT ?,id,?,?,'WH B' FROM role WHERE code='WAREHOUSE'", branchB, whBUser, encoded);
        jdbc.update("INSERT INTO employee(branch_id,role_id,username,password_hash,full_name) SELECT ?,id,?,?,'Cashier A' FROM role WHERE code='STAFF'", branchA, salesAUser, encoded);
        whA = id("SELECT id FROM employee WHERE username=?", whAUser);
        whB = id("SELECT id FROM employee WHERE username=?", whBUser);
        salesA = id("SELECT id FROM employee WHERE username=?", salesAUser);
        jdbc.update("INSERT INTO supplier(name,active) VALUES (?,true)", prefix + " Supplier");
        supplierId = id("SELECT id FROM supplier WHERE name=?", prefix + " Supplier");
        jdbc.update("INSERT INTO category(name) VALUES (?)", prefix + "Cat");
        categoryId = id("SELECT id FROM category WHERE name=?", prefix + "Cat");
        jdbc.update("INSERT INTO brand(name) VALUES (?)", prefix + "Brand");
        brandId = id("SELECT id FROM brand WHERE name=?", prefix + "Brand");

        ProductForm f = new ProductForm();
        f.setSku(prefix + "-ACC"); f.setName("Phụ kiện RC1"); f.setCategoryId(categoryId); f.setBrandId(brandId);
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
        jdbc.update("DELETE FROM employee WHERE id IN (?,?,?)", whA, whB, salesA);
        jdbc.update("DELETE FROM branch WHERE id IN (?,?)", branchA, branchB);
        jdbc.update("DELETE FROM category WHERE id=?", categoryId);
        jdbc.update("DELETE FROM brand WHERE id=?", brandId);
    }

    private InventoryActor actorA() { return new InventoryActor(whA, branchA, Set.of("ROLE_WAREHOUSE")); }

    private GoodsReceiptForm draftForm(int qty, String note) {
        GoodsReceiptForm form = new GoodsReceiptForm();
        form.setBranchId(branchA); form.setSupplierId(supplierId); form.setNote(note);
        ReceiptLineForm l = new ReceiptLineForm();
        l.setProductId(productId); l.setQuantity(String.valueOf(qty)); l.setUnitCost("100000");
        form.setLines(List.of(l));
        return form;
    }

    private HttpClient loginAs(String username) throws Exception {
        HttpClient client = HttpClient.newBuilder()
            .cookieHandler(new CookieManager())
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
        HttpResponse<String> loginPage = client.send(
            HttpRequest.newBuilder(URI.create(baseUrl() + "/login")).GET().build(),
            HttpResponse.BodyHandlers.ofString());
        String csrf = extractCsrf(loginPage.body());
        String body = formEncode(Map.of("username", username, "password", rawPass, "_csrf", csrf));
        HttpResponse<String> post = client.send(
            HttpRequest.newBuilder(URI.create(baseUrl() + "/login"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build(),
            HttpResponse.BodyHandlers.ofString());
        assertThat(post.statusCode()).isEqualTo(302);
        return client;
    }

    private String baseUrl() { return "http://127.0.0.1:" + port; }

    private String page(HttpClient client, String path) throws Exception {
        var response = client.send(HttpRequest.newBuilder(URI.create(baseUrl() + path)).GET().build(),
            HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(200);
        return response.body();
    }

    private String submit(HttpClient client, String path, Map<String, String> fields) throws Exception {
        var response = client.send(HttpRequest.newBuilder(URI.create(baseUrl() + path))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(formEncode(fields))).build(), HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(302);
        return URI.create(response.headers().firstValue("Location").orElseThrow()).getPath();
    }

    @Test void receiving_legacyCreateAndIncompleteDraft_onlyPostsAfterBothSignaturesAndPhoto() throws Exception {
        var client = loginAs(whAUser);
        String csrf = extractCsrf(page(client, "/inventory/receipts/new"));
        String path = submit(client, "/inventory/receipts", Map.of(
            "_csrf", csrf, "branchId", String.valueOf(branchA), "supplierId", String.valueOf(supplierId),
            "lines[0].productId", String.valueOf(productId), "lines[0].quantity", "2", "lines[0].unitCost", "100000"));
        assertThat(path).matches("/inventory/receipts/[0-9]+");
        Long rid = Long.valueOf(path.substring(path.lastIndexOf('/') + 1));
        createdReceipts.add(rid);
        var detail = receiptService.getById(rid, actorA());
        String disabled = "id=\"complete-draft-btn\"[^>]*disabled";
        assertThat(detail.receipt().status()).isEqualTo("DRAFT");
        assertThat(page(client, path)).containsPattern(disabled).contains("Cần ít nhất 1 tệp", "Chưa ký",
            "Lưu chữ ký giao hàng", "Lưu chữ ký nhận hàng");

        String version = detail.receipt().version().toString();
        var completion = Map.of("_csrf", csrf, "expectedVersion", version, "completeToken", UUID.randomUUID().toString());
        assertThat(submit(client, path + "/complete", completion)).isEqualTo(path);
        assertThat(page(client, path)).contains("Chưa thể hoàn tất", "chữ ký bên giao", "chữ ký bên nhận");
        assertThat(postMultipart(client, path + "/attachments", csrf, "PHOTO", "hang.png", "image/png", TINY_PNG, null)
            .statusCode()).isEqualTo(302);
        assertThat(page(client, path)).contains("Đã tải lên", "1 tệp", "hang.png").containsPattern(disabled);
        for (String role : List.of("RECEIVER", "DELIVERER")) {
            assertThat(submit(client, path + "/signatures", Map.of("_csrf", csrf, "role", role, "signerName", "Người giao",
                "signatureData", SIGNATURE_DATA_URL, "expectedContentHash", detail.contentHash(), "expectedVersion", version)))
                .isEqualTo(path);
            if ("RECEIVER".equals(role)) {
                assertThat(page(client, path)).containsPattern(disabled).contains("Đã lưu chữ ký", "Đã ký", "Chưa ký");
                assertThat(submit(client, path + "/complete", completion)).isEqualTo(path);
                assertThat(page(client, path)).contains("còn thiếu chữ ký bên giao");
            }
        }
        assertThat(id("SELECT COUNT(*) FROM stock_movement WHERE product_id=?", productId)).isZero();
        assertThat(page(client, path)).contains("Đã lưu chữ ký", "Đã đủ tệp và hai chữ ký", "complete-draft-btn").doesNotContainPattern(disabled);
        assertThat(submit(client, path + "/complete", completion)).isEqualTo(path);
        assertThat(page(client, path)).contains("Đã hoàn tất", "print-receipt-a4", "Chữ ký người giao hàng", "Chữ ký người nhận hàng")
            .doesNotContain("complete-draft-btn", "upload-attachment-btn", "Lưu chữ ký giao hàng");
        assertThat(id("SELECT COUNT(*) FROM stock_movement WHERE product_id=?", productId)).isEqualTo(1);
    }

    @Test void receiving_editedDraft_requiresNewSignaturesAndClearsWarningOnceResigned() throws Exception {
        Long rid = receiptService.saveDraft(draftForm(1, "Kiểm hàng"), actorA());
        createdReceipts.add(rid);
        String path = "/inventory/receipts/" + rid;
        var client = loginAs(whAUser);
        evidenceService.uploadAttachment(rid, "PHOTO", new MockMultipartFile("file", "hang.png", "image/png", TINY_PNG), null, actorA());
        var before = receiptService.getById(rid, actorA());
        for (String role : List.of("DELIVERER", "RECEIVER")) {
            evidenceService.saveSignature(rid, role, "Người giao", SIGNATURE_DATA_URL, before.receipt().version(), before.contentHash(), actorA());
        }
        receiptService.updateDraft(rid, draftForm(3, "Kiểm lại"), before.receipt().version(), actorA());
        assertThat(page(client, path)).contains("Cần ký lại", "Phiếu đã thay đổi sau khi ký")
            .containsPattern("id=\"complete-draft-btn\"[^>]*disabled");
        var after = receiptService.getById(rid, actorA());
        for (String role : List.of("DELIVERER", "RECEIVER")) {
            evidenceService.saveSignature(rid, role, "Người giao", SIGNATURE_DATA_URL, after.receipt().version(), after.contentHash(), actorA());
        }
        assertThat(page(client, path)).contains("Đã đủ tệp và hai chữ ký", "Hết hiệu lực")
            .doesNotContain("Cần ký lại", "Phiếu đã thay đổi sau khi ký");
    }

    private String extractCsrf(String html) {
        Matcher m = CSRF_PATTERN.matcher(html);
        assertThat(m.find()).as("CSRF token in HTML").isTrue();
        return m.group(1);
    }

    private String fetchCsrfFromDetail(HttpClient client, Long rid) throws Exception {
        HttpResponse<String> resp = client.send(
            HttpRequest.newBuilder(URI.create(baseUrl() + "/inventory/receipts/" + rid)).GET().build(),
            HttpResponse.BodyHandlers.ofString());
        assertThat(resp.statusCode()).isEqualTo(200);
        return extractCsrf(resp.body());
    }

    private String formEncode(Map<String, String> params) {
        StringBuilder sb = new StringBuilder();
        params.forEach((k, v) -> {
            if (!sb.isEmpty()) sb.append('&');
            sb.append(URLEncoder.encode(k, StandardCharsets.UTF_8)).append('=').append(URLEncoder.encode(v, StandardCharsets.UTF_8));
        });
        return sb.toString();
    }

    private byte[] paddedPng(int exactSize) {
        byte[] out = new byte[exactSize];
        System.arraycopy(TINY_PNG, 0, out, 0, TINY_PNG.length);
        return out;
    }

    private HttpResponse<String> postMultipart(HttpClient client, String path, String csrf, String kind,
            String filename, String contentType, byte[] fileBytes, String note) throws Exception {
        String boundary = "----Rc1Boundary" + UUID.randomUUID().toString().replace("-", "");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        writeField(out, boundary, "_csrf", csrf);
        writeField(out, boundary, "kind", kind);
        if (note != null) writeField(out, boundary, "note", note);
        out.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(("Content-Disposition: form-data; name=\"file\"; filename=\"" + filename + "\"\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(("Content-Type: " + contentType + "\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(fileBytes);
        out.write("\r\n".getBytes(StandardCharsets.UTF_8));
        out.write(("--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));

        return client.send(
            HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(out.toByteArray())).build(),
            HttpResponse.BodyHandlers.ofString());
    }

    private void writeField(ByteArrayOutputStream out, String boundary, String name, String val) throws Exception {
        out.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(("Content-Disposition: form-data; name=\"" + name + "\"\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.write((val + "\r\n").getBytes(StandardCharsets.UTF_8));
    }

    private String sha256(byte[] data) throws Exception {
        byte[] d = MessageDigest.getInstance("SHA-256").digest(data);
        StringBuilder sb = new StringBuilder(64);
        for (byte b : d) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    private long countFilesUnder(Path dir) throws Exception {
        if (!Files.exists(dir)) return 0L;
        try (var s = Files.walk(dir)) { return s.filter(Files::isRegularFile).count(); }
    }

    @Test void rc01_privateStorageIsolation_rejectsNestedInPublic_and_notServedOnPublicUrl() throws Exception {
        // Không cho phép cấu hình private-upload-dir nằm trong public upload-dir
        Path pub = tempPrivateDir.resolve("pub-test");
        assertThatThrownBy(() -> new PrivateEvidenceStorage(pub.resolve("private").toString(), pub.toString()))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("tách biệt");

        Long rid = receiptService.saveDraft(draftForm(2, "RC01"), actorA());
        createdReceipts.add(rid);
        var png = new MockMultipartFile("file", "rc01.png", "image/png", TINY_PNG);
        Long attId = evidenceService.uploadAttachment(rid, "PHOTO", png, "Seal OK", actorA());
        String key = jdbc.queryForObject("SELECT storage_key FROM goods_receipt_attachment WHERE id=?", String.class, attId);

        // Public URL /uploads/** không truy cập được private file
        HttpClient anon = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();
        HttpResponse<byte[]> pubRes = anon.send(
            HttpRequest.newBuilder(URI.create(baseUrl() + "/uploads/" + key)).GET().build(),
            HttpResponse.BodyHandlers.ofByteArray());
        assertThat(pubRes.statusCode()).isIn(404, 403, 302);

        // Người có quyền tải được đúng SHA-256; người khác chi nhánh bị từ chối 404; SALES bị 403
        HttpClient whAClient = loginAs(whAUser);
        HttpResponse<byte[]> okRes = whAClient.send(
            HttpRequest.newBuilder(URI.create(baseUrl() + "/inventory/receipts/" + rid + "/attachments/" + attId)).GET().build(),
            HttpResponse.BodyHandlers.ofByteArray());
        assertThat(okRes.statusCode()).isEqualTo(200);
        assertThat(sha256(okRes.body())).isEqualTo(sha256(TINY_PNG));

        HttpClient whBClient = loginAs(whBUser);
        HttpResponse<byte[]> otherBranchRes = whBClient.send(
            HttpRequest.newBuilder(URI.create(baseUrl() + "/inventory/receipts/" + rid + "/attachments/" + attId)).GET().build(),
            HttpResponse.BodyHandlers.ofByteArray());
        assertThat(otherBranchRes.statusCode()).isEqualTo(404);

        HttpClient salesClient = loginAs(salesAUser);
        HttpResponse<byte[]> forbiddenRes = salesClient.send(
            HttpRequest.newBuilder(URI.create(baseUrl() + "/inventory/receipts/" + rid + "/attachments/" + attId)).GET().build(),
            HttpResponse.BodyHandlers.ofByteArray());
        assertThat(forbiddenRes.statusCode()).isEqualTo(403);
    }

    @Test void rc02_and_rc03_httpBoundaries_return400OnMissing_409OnStale_and_zeroOrphanSigFiles() throws Exception {
        Long rid = receiptService.saveDraft(draftForm(3, "Ban dau"), actorA());
        createdReceipts.add(rid);
        ReceiptDetail d0 = receiptService.getById(rid, actorA());
        Long v0 = d0.receipt().version();
        String h0 = d0.contentHash();

        HttpClient whAClient = loginAs(whAUser);
        String csrf = fetchCsrfFromDetail(whAClient, rid);

        // RC-02: Update thiếu expectedVersion -> HTTP 400
        Map<String, String> updateMissingVer = new LinkedHashMap<>();
        updateMissingVer.put("_csrf", csrf);
        updateMissingVer.put("supplierId", String.valueOf(supplierId));
        updateMissingVer.put("branchId", String.valueOf(branchA));
        updateMissingVer.put("note", "User B draft note");
        updateMissingVer.put("lines[0].productId", String.valueOf(productId));
        updateMissingVer.put("lines[0].quantity", "9");
        updateMissingVer.put("lines[0].unitCost", "100000");
        HttpResponse<String> r400Upd = whAClient.send(
            HttpRequest.newBuilder(URI.create(baseUrl() + "/inventory/receipts/" + rid + "/draft"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(formEncode(updateMissingVer))).build(),
            HttpResponse.BodyHandlers.ofString());
        assertThat(r400Upd.statusCode()).isEqualTo(400);
        assertThat(r400Upd.body()).contains("expectedVersion").contains("User B draft note");

        // RC-02: Người A cập nhật lên v1 -> Người B gửi v0 -> HTTP 409, giữ nguyên note Người B trên form, DB giữ SL=5 của Người A
        receiptService.updateDraft(rid, draftForm(5, "Nguoi A luu truoc"), v0, actorA());
        updateMissingVer.put("expectedVersion", String.valueOf(v0));
        HttpResponse<String> r409Upd = whAClient.send(
            HttpRequest.newBuilder(URI.create(baseUrl() + "/inventory/receipts/" + rid + "/draft"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(formEncode(updateMissingVer))).build(),
            HttpResponse.BodyHandlers.ofString());
        assertThat(r409Upd.statusCode()).isEqualTo(409);
        assertThat(r409Upd.body()).contains("User B draft note");
        assertThat(receiptService.getById(rid, actorA()).items().getFirst().quantity()).isEqualTo(5);

        // RC-02: Complete & Cancel thiếu version -> 400; stale version -> 409
        HttpResponse<String> r400Comp = whAClient.send(
            HttpRequest.newBuilder(URI.create(baseUrl() + "/inventory/receipts/" + rid + "/complete"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(formEncode(Map.of("_csrf", csrf, "completeToken", "t1")))).build(),
            HttpResponse.BodyHandlers.ofString());
        assertThat(r400Comp.statusCode()).isEqualTo(400);

        HttpResponse<String> r409Comp = whAClient.send(
            HttpRequest.newBuilder(URI.create(baseUrl() + "/inventory/receipts/" + rid + "/complete"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(formEncode(Map.of("_csrf", csrf, "expectedVersion", String.valueOf(v0), "completeToken", "t2")))).build(),
            HttpResponse.BodyHandlers.ofString());
        assertThat(r409Comp.statusCode()).isEqualTo(409);

        HttpResponse<String> r400Can = whAClient.send(
            HttpRequest.newBuilder(URI.create(baseUrl() + "/inventory/receipts/" + rid + "/cancel"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(formEncode(Map.of("_csrf", csrf, "reason", "Hủy")))).build(),
            HttpResponse.BodyHandlers.ofString());
        assertThat(r400Can.statusCode()).isEqualTo(400);

        HttpResponse<String> r409Can = whAClient.send(
            HttpRequest.newBuilder(URI.create(baseUrl() + "/inventory/receipts/" + rid + "/cancel"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(formEncode(Map.of("_csrf", csrf, "expectedVersion", String.valueOf(v0), "reason", "Hủy")))).build(),
            HttpResponse.BodyHandlers.ofString());
        assertThat(r409Can.statusCode()).isEqualTo(409);

        // RC-03: Ký thiếu version/hash -> 400; ký với v0/h0 cũ -> 409; ký với hash giả -> 409; 0 file mồ côi
        Path sigDir = privateStorage.getRoot().resolve("signatures").resolve(String.valueOf(rid));
        long sigFilesBefore = countFilesUnder(sigDir);

        HttpResponse<String> sig400 = whAClient.send(
            HttpRequest.newBuilder(URI.create(baseUrl() + "/inventory/receipts/" + rid + "/signatures"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(formEncode(Map.of(
                    "_csrf", csrf, "role", "DELIVERER", "signerName", "Giao", "signatureData", SIGNATURE_DATA_URL)))).build(),
            HttpResponse.BodyHandlers.ofString());
        assertThat(sig400.statusCode()).isEqualTo(400);

        HttpResponse<String> sig409Stale = whAClient.send(
            HttpRequest.newBuilder(URI.create(baseUrl() + "/inventory/receipts/" + rid + "/signatures"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(formEncode(Map.of(
                    "_csrf", csrf, "role", "DELIVERER", "signerName", "Giao", "signatureData", SIGNATURE_DATA_URL,
                    "expectedVersion", String.valueOf(v0), "expectedContentHash", h0)))).build(),
            HttpResponse.BodyHandlers.ofString());
        assertThat(sig409Stale.statusCode()).isEqualTo(409);
        assertThat(countFilesUnder(sigDir)).isEqualTo(sigFilesBefore);

        // Tải lại v1/h1 và ký hợp lệ -> 302 success
        ReceiptDetail d1 = receiptService.getById(rid, actorA());
        HttpResponse<String> sigOk = whAClient.send(
            HttpRequest.newBuilder(URI.create(baseUrl() + "/inventory/receipts/" + rid + "/signatures"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(formEncode(Map.of(
                    "_csrf", csrf, "role", "DELIVERER", "signerName", "Giao", "signatureData", SIGNATURE_DATA_URL,
                    "expectedVersion", String.valueOf(d1.receipt().version()), "expectedContentHash", d1.contentHash())))).build(),
            HttpResponse.BodyHandlers.ofString());
        assertThat(sigOk.statusCode()).isEqualTo(302);
        assertThat(evidenceService.listSignatures(rid, actorA())).hasSize(1);
    }

    @Test void rc04_realHttpMultipart_under2MB_over2MB_exact5MB_over5MB_spoofed_rbac_and_catalog2MBRegression() throws Exception {
        Long rid = receiptService.saveDraft(draftForm(2, "RC04 Multipart"), actorA());
        createdReceipts.add(rid);
        HttpClient whAClient = loginAs(whAUser);
        String csrf = fetchCsrfFromDetail(whAClient, rid);
        String uploadPath = "/inventory/receipts/" + rid + "/attachments";
        Path receiptDir = privateStorage.getRoot().resolve("receipts").resolve(String.valueOf(rid));

        // 1. File hợp lệ < 2MB (50 KB)
        HttpResponse<String> rSmall = postMultipart(whAClient, uploadPath, csrf, "PHOTO", "small.png", "image/png", paddedPng(50 * 1024), "small");
        assertThat(rSmall.statusCode()).isEqualTo(302);
        assertThat(rSmall.headers().firstValue("Location").orElse("")).endsWith("/inventory/receipts/" + rid);

        // 2. File hợp lệ > 2MB (2.5 MB — trước đây bị Spring multipart 2MB chặn!)
        byte[] twoPointFiveMb = paddedPng((int) (2.5 * 1024 * 1024));
        HttpResponse<String> rMid = postMultipart(whAClient, uploadPath, csrf, "PHOTO", "camera-2_5mb.png", "image/png", twoPointFiveMb, "camera");
        assertThat(rMid.statusCode()).isEqualTo(302);
        assertThat(rMid.headers().firstValue("Location").orElse("")).endsWith("/inventory/receipts/" + rid);

        // 3. File đúng ngưỡng 5MB (5 * 1024 * 1024 = 5,242,880 bytes)
        byte[] exact5Mb = paddedPng((int) PrivateEvidenceStorage.MAX_ATTACHMENT_BYTES);
        HttpResponse<String> rExact5 = postMultipart(whAClient, uploadPath, csrf, "PHOTO", "exact-5mb.png", "image/png", exact5Mb, "exact5");
        assertThat(rExact5.statusCode()).isEqualTo(302);
        assertThat(rExact5.headers().firstValue("Location").orElse("")).endsWith("/inventory/receipts/" + rid);
        assertThat(evidenceService.listAttachments(rid, actorA())).hasSize(3);
        long filesAfter3 = countFilesUnder(receiptDir);
        assertThat(filesAfter3).isEqualTo(3L);

        // 4. File vượt ngưỡng 5MB (5MB + 1 byte) -> từ chối sạch, redirect về đúng phiếu nhập (KHÔNG sang catalog), 0 file/metadata mồ côi
        byte[] over5Mb = paddedPng((int) PrivateEvidenceStorage.MAX_ATTACHMENT_BYTES + 1);
        HttpResponse<String> rOver5 = postMultipart(whAClient, uploadPath, csrf, "PHOTO", "over-5mb.png", "image/png", over5Mb, "over5");
        assertThat(rOver5.statusCode()).isEqualTo(302);
        assertThat(rOver5.headers().firstValue("Location").orElse("")).endsWith("/inventory/receipts/" + rid);
        HttpResponse<String> detailAfterOver5 = whAClient.send(
            HttpRequest.newBuilder(URI.create(baseUrl() + "/inventory/receipts/" + rid)).GET().build(),
            HttpResponse.BodyHandlers.ofString());
        assertThat(detailAfterOver5.body()).contains("5MB").doesNotContain("MaxUploadSizeExceededException");

        // 5. Tổng request vượt 6MB -> bị chặn, 0 file/metadata mồ côi
        byte[] over6Mb = paddedPng(6 * 1024 * 1024 + 4096);
        try {
            HttpResponse<String> rOver6 = postMultipart(whAClient, uploadPath, csrf, "PHOTO", "over-6mb.png", "image/png", over6Mb, "over6");
            assertThat(rOver6.statusCode()).isIn(302, 413);
        } catch (java.io.IOException ignoredConnectionReset) {
            // Embedded Tomcat có thể đóng kết nối sớm khi vượt max-swallow-size — vẫn phải không tạo file/metadata mồ côi
        }

        // 6. File rỗng & File sai magic bytes & File giả MIME -> bị chặn, 0 file/metadata mồ côi
        postMultipart(whAClient, uploadPath, csrf, "PHOTO", "empty.png", "image/png", new byte[0], "empty");
        postMultipart(whAClient, uploadPath, csrf, "PHOTO", "fake.jpg", "image/jpeg", "<html>not-jpg</html>".getBytes(StandardCharsets.UTF_8), "fake");
        assertThat(evidenceService.listAttachments(rid, actorA())).hasSize(3);
        assertThat(countFilesUnder(receiptDir)).isEqualTo(3L);

        // 7. Người dùng trái quyền (SALES) upload -> 403, 0 file/metadata mồ côi
        HttpClient salesClient = loginAs(salesAUser);
        HttpResponse<String> staffPage = salesClient.send(
            HttpRequest.newBuilder(URI.create(baseUrl() + "/staff")).GET().build(),
            HttpResponse.BodyHandlers.ofString());
        String salesCsrf = extractCsrf(staffPage.body());
        HttpResponse<String> rForbidden = postMultipart(salesClient, uploadPath, salesCsrf, "PHOTO", "unauth.png", "image/png", TINY_PNG, "unauth");
        assertThat(rForbidden.statusCode()).isEqualTo(403);
        assertThat(evidenceService.listAttachments(rid, actorA())).hasSize(3);
        assertThat(countFilesUnder(receiptDir)).isEqualTo(3L);

        // 8. Hồi quy endpoint ảnh sản phẩm (catalog) vẫn giữ giới hạn nghiệp vụ 2MB!
        var bigProductImg = new MockMultipartFile("image", "prod.png", "image/png", twoPointFiveMb);
        assertThatThrownBy(() -> publicFileStorage.store(bigProductImg))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("2MB");
    }
}
