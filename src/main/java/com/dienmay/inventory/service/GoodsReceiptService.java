package com.dienmay.inventory.service;

import com.dienmay.catalog.entity.*;
import com.dienmay.catalog.repository.ProductRepository;
import com.dienmay.common.exception.*;
import com.dienmay.inventory.dto.*;
import com.dienmay.inventory.entity.*;
import com.dienmay.inventory.repository.*;
import com.dienmay.inventory.serial.*;
import com.dienmay.inventory.context.*;
import com.dienmay.inventory.security.*;
import com.dienmay.organization.repository.*;
import com.dienmay.organization.entity.*;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class GoodsReceiptService {
    private final Clock clock;
    private final GoodsReceiptRepository receipts;
    private final GoodsReceiptItemRepository items;
    private final GoodsReceiptDraftSerialRepository draftSerials;
    private final GoodsReceiptAuditLogRepository auditLogs;
    private final GoodsReceiptSignatureRepository signatures;
    private final GoodsReceiptAttachmentRepository attachments;
    private final SupplierRepository suppliers;
    private final ProductRepository products;
    private final SerialItemRepository serials;
    private final SerialStateService serialState;
    private final SerialNumberRules rules;
    private final StockService stock;
    private final BranchRepository branches;
    private final EmployeeRepository employees;
    private final InventoryAccess access;

    public GoodsReceiptService(GoodsReceiptRepository receipts, GoodsReceiptItemRepository items,
            GoodsReceiptDraftSerialRepository draftSerials, GoodsReceiptAuditLogRepository auditLogs,
            GoodsReceiptSignatureRepository signatures, GoodsReceiptAttachmentRepository attachments,
            SupplierRepository suppliers, ProductRepository products, SerialItemRepository serials,
            SerialStateService serialState, SerialNumberRules rules, StockService stock,
            BranchRepository branches, EmployeeRepository employees, InventoryAccess access, Clock clock) {
        this.clock = clock;
        this.receipts = receipts; this.items = items; this.draftSerials = draftSerials; this.auditLogs = auditLogs;
        this.signatures = signatures;
        this.attachments = attachments;
        this.suppliers = suppliers; this.products = products; this.serials = serials; this.serialState = serialState;
        this.rules = rules; this.stock = stock; this.branches = branches; this.employees = employees; this.access = access;
    }

    private record Prepared(int row, Product product, int quantity, BigDecimal unitCost, List<String> serials) {}
    private record ValidatedReceipt(Long branchId, Branch branch, Supplier supplier, Employee employee, List<Prepared> prepared, String contentHash) {}

    private ValidatedReceipt validateAndPrepare(GoodsReceiptForm form, InventoryActor actor) {
        Long branchId = access.branch(form.getBranchId(), actor, false);
        List<String> errors = new ArrayList<>();
        Branch branch = branchId == null ? null : branches.findById(branchId).orElse(null);
        if (branch == null || !branch.isActive()) { errors.add("Phiếu nhập: vui lòng chọn chi nhánh đang hoạt động."); }
        Supplier supplier = form.getSupplierId() == null ? null : suppliers.findForUpdate(form.getSupplierId()).orElse(null);
        if (supplier == null || !supplier.isActive()) { errors.add("Phiếu nhập: vui lòng chọn nhà cung cấp đang hoạt động."); }
        Employee employee = employees.findById(actor.employeeId()).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy nhân viên nhập kho."));
        var lines = form.getLines() == null ? List.<ReceiptLineForm>of() : form.getLines();
        if (lines.isEmpty()) { errors.add("Phiếu nhập: phải có ít nhất một dòng hàng."); }
        Set<Long> ids = lines.stream().filter(Objects::nonNull).map(ReceiptLineForm::getProductId)
                .filter(Objects::nonNull).collect(Collectors.toCollection(TreeSet::new));
        // Khóa theo thứ tự ID để kiểm tra ACTIVE/loại serial không đổi trong lúc nhập.
        Map<Long, Product> productMap = ids.isEmpty() ? Map.of() : products.findAllLockedByIdIn(ids).stream()
                .collect(Collectors.toMap(Product::getId, product -> product));
        Map<Long, Integer> firstProduct = new HashMap<>();
        Map<String, Integer> firstSerial = new LinkedHashMap<>();
        Map<String, Set<Integer>> serialRows = new LinkedHashMap<>();
        List<Prepared> prepared = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            int row = i + 1;
            ReceiptLineForm line = lines.get(i);
            if (line == null) { errors.add("Dòng " + row + ": thiếu thông tin."); continue; }
            BigDecimal cost = parseCost(line.getUnitCost(), row, errors);
            Product product = productMap.get(line.getProductId());
            if (product == null) { errors.add("Dòng " + row + ": sản phẩm không tồn tại."); continue; }
            Integer previousProduct = firstProduct.putIfAbsent(product.getId(), row);
            if (previousProduct != null) { errors.add("Dòng " + row + ": sản phẩm trùng dòng " + previousProduct + ", mỗi sản phẩm chỉ có một dòng."); }
            if (product.getStatus() != ProductStatus.ACTIVE) { errors.add("Dòng " + row + ": sản phẩm đã ngừng kinh doanh."); }
            List<String> normalized = new ArrayList<>();
            int quantity = 0;
            if (product.isTracksSerial()) {
                String text = line.getSerialText() == null ? "" : line.getSerialText();
                List<String> values = Arrays.stream(text.split("[,\r\n]+")).map(String::strip).filter(value -> !value.isEmpty()).toList();
                if (values.size() > 500) { errors.add("Dòng " + row + ": tối đa 500 Serial, vui lòng chia nhỏ phiếu."); }
                if (values.isEmpty()) { errors.add("Dòng " + row + ": chưa nhập danh sách Serial."); }
                for (String value : values.stream().limit(500).toList()) {
                    SerialNumberRules.Result result = rules.validate(value, product.getSerialType());
                    if (!result.valid()) { errors.add("Dòng " + row + ": " + result.reason() + " [" + value + "]"); continue; }
                    Integer previous = firstSerial.putIfAbsent(result.normalized(), row);
                    if (previous != null) { errors.add("Dòng " + row + ": Serial " + result.normalized() + " trùng dòng " + previous + "."); }
                    serialRows.computeIfAbsent(result.normalized(), key -> new LinkedHashSet<>()).add(row);
                    normalized.add(result.normalized());
                }
                quantity = normalized.size();
            } else {
                try { quantity = Integer.parseInt(line.getQuantity() == null ? "" : line.getQuantity().strip()); }
                catch (NumberFormatException exception) { errors.add("Dòng " + row + ": số lượng phải là số nguyên dương."); }
                if (quantity <= 0 && line.getQuantity() != null && line.getQuantity().strip().matches("-?[0-9]+")) {
                    errors.add("Dòng " + row + ": số lượng phải lớn hơn 0.");
                }
            }
            prepared.add(new Prepared(row, product, quantity, cost, normalized));
        }
        if (!firstSerial.isEmpty()) {
            for (SerialItem existing : serials.findAllBySerialNoIn(firstSerial.keySet())) {
                String number = rules.normalize(existing.getSerialNo());
                for (Integer row : serialRows.getOrDefault(number, Set.of())) {
                    errors.add("Dòng " + row + ": Serial " + number + " đã tồn tại trong hệ thống.");
                }
            }
        }
        if (!errors.isEmpty()) { throw new ReceiptValidationException(errors); }
        String hash = computeContentHash(branchId, supplier.getId(), form.getNote(), prepared);
        return new ValidatedReceipt(branchId, branch, supplier, employee, prepared, hash);
    }

    private void postToInventory(GoodsReceipt receipt, List<Prepared> prepared, Long branchId, InventoryActor actor, String note, boolean saveItems) {
        for (Prepared line : prepared) {
            if (saveItems) {
                GoodsReceiptItem item = new GoodsReceiptItem();
                item.setReceipt(receipt); item.setProduct(line.product()); item.setQuantity(line.quantity()); item.setUnitCost(line.unitCost());
                items.save(item);
            }
            try {
                if (line.product().isTracksSerial()) {
                    TransitionContext context = new TransitionContext("GOODS_RECEIPT", receipt.getId(), ActorType.EMPLOYEE, actor.employeeId(), note, null);
                    for (String number : line.serials()) {
                        serialState.register(line.product().getId(), branchId, receipt.getId(), number, line.unitCost(), context, true);
                    }
                } else {
                    stock.increase(branchId, line.product().getId(), line.quantity(),
                            new StockContext("GOODS_RECEIPT", receipt.getId(), ActorType.EMPLOYEE, actor.employeeId(), note));
                }
            } catch (BusinessException exception) {
                throw new ReceiptValidationException(List.of("Dòng " + line.row() + ": " + exception.getMessage()));
            }
        }
    }

    // Chỉ GoodsReceiptSeedService gọi để khởi tạo dữ liệu mẫu.
    @Transactional
    Long createSeedReceipt(GoodsReceiptForm form, InventoryActor actor) {
        ValidatedReceipt v = validateAndPrepare(form, actor);
        LocalDateTime now = LocalDateTime.now(clock);
        GoodsReceipt receipt = new GoodsReceipt();
        receipt.setCode("TMP-" + UUID.randomUUID());
        receipt.setSupplier(v.supplier()); receipt.setBranch(v.branch()); receipt.setCreatedBy(v.employee());
        receipt.setNote(form.getNote()); receipt.setStatus("COMPLETED");
        receipt.setCompletedAt(now); receipt.setCompletedBy(v.employee());
        receipt.setContentHash(v.contentHash());
        receipt = receipts.saveAndFlush(receipt);
        receipt.setCode("PN-" + LocalDate.now(clock).format(DateTimeFormatter.BASIC_ISO_DATE)
                + "-" + String.format(Locale.ROOT, "%05d", receipt.getId()));
        postToInventory(receipt, v.prepared(), v.branchId(), actor, form.getNote(), true);
        receipts.flush();
        recordAudit(receipt, "CREATE_COMPLETED", null, "COMPLETED", v.employee(), "Khởi tạo phiếu nhập dữ liệu mẫu.");
        return receipt.getId();
    }

    @Transactional
    public Long saveDraft(GoodsReceiptForm form, InventoryActor actor) {
        ValidatedReceipt v = validateAndPrepare(form, actor);
        LocalDateTime now = LocalDateTime.now(clock);
        GoodsReceipt receipt = new GoodsReceipt();
        receipt.setCode("TMP-" + UUID.randomUUID());
        receipt.setSupplier(v.supplier()); receipt.setBranch(v.branch()); receipt.setCreatedBy(v.employee());
        receipt.setUpdatedBy(v.employee()); receipt.setUpdatedAt(now);
        receipt.setNote(form.getNote()); receipt.setStatus("DRAFT");
        receipt.setContentHash(v.contentHash());
        receipt = receipts.saveAndFlush(receipt);
        receipt.setCode("PN-" + LocalDate.now(clock).format(DateTimeFormatter.BASIC_ISO_DATE)
                + "-" + String.format(Locale.ROOT, "%05d", receipt.getId()));
        saveDraftLines(receipt, v.prepared());
        receipts.flush();
        recordAudit(receipt, "CREATE_DRAFT", null, "DRAFT", v.employee(), "Lưu nháp phiếu nhập (" + v.prepared().size() + " dòng, chưa ghi tồn kho).");
        return receipt.getId();
    }

    @Transactional
    public Long updateDraft(Long id, GoodsReceiptForm form, Long expectedVersion, InventoryActor actor) {
        access.requireInventory(actor);
        requireExpectedVersion(expectedVersion);
        GoodsReceipt receipt = receipts.findForUpdate(id).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phiếu nhập."));
        access.receiptBranch(receipt.getBranch().getId(), actor);
        if (!receipt.isDraft()) {
            throw new ConflictException("Chỉ được chỉnh sửa phiếu đang ở trạng thái Nháp.");
        }
        verifyExpectedVersion(expectedVersion, receipt,
            "Phiếu nhập đã được người khác cập nhật (phiên bản thay đổi). Vui lòng tải lại trước khi lưu.");
        // Chi nhánh của phiếu nháp không tự đổi sang chi nhánh ngoài phạm vi
        if (form.getBranchId() == null) form.setBranchId(receipt.getBranch().getId());
        ValidatedReceipt v = validateAndPrepare(form, actor);
        draftSerials.deleteAllByReceiptId(id);
        draftSerials.flush();
        items.deleteAllByReceiptId(id);
        items.flush();
        String oldHash = receipt.getContentHash();
        LocalDateTime now = LocalDateTime.now(clock);
        receipt.setSupplier(v.supplier());
        receipt.setBranch(v.branch());
        receipt.setNote(form.getNote());
        receipt.setUpdatedBy(v.employee());
        receipt.setUpdatedAt(now);
        receipt.setContentHash(v.contentHash());
        saveDraftLines(receipt, v.prepared());
        int invalidatedCount = 0;
        if (!Objects.equals(oldHash, v.contentHash())) {
            invalidatedCount = signatures.invalidateAllActive(id, now, "Nội dung phiếu nhập đã thay đổi sau khi ký; yêu cầu ký lại.");
        }
        receipts.flush();
        String auditMsg = "Cập nhật phiếu nhập nháp (" + v.prepared().size() + " dòng)."
            + (invalidatedCount > 0 ? " Đã vô hiệu hóa " + invalidatedCount + " chữ ký cũ do thay đổi nội dung." : "");
        recordAudit(receipt, "UPDATE_DRAFT", "DRAFT", "DRAFT", v.employee(), auditMsg);
        return receipt.getId();
    }

    @Transactional
    public Long completeDraft(Long id, Long expectedVersion, String completeToken, InventoryActor actor) {
        access.requireInventory(actor);
        requireExpectedVersion(expectedVersion);
        String token = (completeToken == null || completeToken.isBlank()) ? null : completeToken.strip();
        GoodsReceipt receipt = receipts.findForUpdate(id).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phiếu nhập."));
        access.receiptBranch(receipt.getBranch().getId(), actor);
        if (receipt.isCompleted()) {
            // Retry idempotent chỉ hợp lệ khi khớp đúng phiếu, đúng token, đúng quyền/chi nhánh (đã kiểm tra trên)
            // và expectedVersion khớp phiên bản trước khi hoàn tất (version - 1) hoặc phiên bản hiện tại.
            long currentVer = receipt.getVersion() == null ? 0L : receipt.getVersion();
            boolean validRetryVersion = expectedVersion.equals(currentVer) || expectedVersion.equals(currentVer - 1L);
            if (token != null && token.equals(receipt.getCompleteToken()) && validRetryVersion) {
                return id;
            }
            throw new ConflictException("Phiếu nhập đã được hoàn tất trước đó, không thể hoàn tất lần hai.");
        }
        if (receipt.isCancelled()) {
            throw new ConflictException("Phiếu nhập đã bị hủy, không thể hoàn tất.");
        }
        verifyExpectedVersion(expectedVersion, receipt,
            "Phiếu nhập đã bị thay đổi bởi người khác. Vui lòng tải lại để kiểm tra trước khi hoàn tất.");
        if (token != null) {
            var existingByToken = receipts.findByCompleteToken(token);
            if (existingByToken.isPresent() && !existingByToken.get().getId().equals(id)) {
                throw new BusinessException("Mã xác nhận hoàn tất (completeToken) không hợp lệ hoặc đã được dùng cho phiếu khác.");
            }
        }
        // Kiểm tra lại toàn bộ dữ liệu tại thời điểm hoàn tất, không tin dữ liệu nháp cũ.
        GoodsReceiptForm currentForm = toForm(receipt);
        ValidatedReceipt v = validateAndPrepare(currentForm, actor);
        // Ký, thêm/xóa tệp và hoàn tất cùng khóa dòng phiếu nhập. Kiểm lại trước khi ghi tồn.
        if (!v.contentHash().equals(receipt.getContentHash())) {
            throw new ConflictException("Nội dung phiếu đã thay đổi. Vui lòng kiểm tra, lưu nháp và ký lại.");
        }
        ReceiptReadiness readiness = ReceiptReadiness.of(attachments.countByReceiptId(id),
            signatures.findActiveRoles(id, v.contentHash()));
        if (!readiness.ready()) {
            throw new BusinessException("Chưa thể hoàn tất vì còn thiếu " + String.join(", ", readiness.missing()) + ".");
        }
        postToInventory(receipt, v.prepared(), v.branchId(), actor, receipt.getNote(), false);
        draftSerials.deleteAllByReceiptId(id);
        LocalDateTime now = LocalDateTime.now(clock);
        receipt.setStatus("COMPLETED");
        receipt.setCompleteToken(token != null ? token : UUID.randomUUID().toString());
        receipt.setCompletedAt(now);
        receipt.setCompletedBy(v.employee());
        receipt.setUpdatedAt(now);
        receipt.setUpdatedBy(v.employee());
        receipt.setContentHash(v.contentHash());
        receipts.flush();
        recordAudit(receipt, "COMPLETE", "DRAFT", "COMPLETED", v.employee(), "Hoàn tất nhập kho và ghi nhận tồn kho chính thức.");
        return receipt.getId();
    }

    @Transactional
    public Long cancelDraft(Long id, Long expectedVersion, String reason, InventoryActor actor) {
        access.requireInventory(actor);
        requireExpectedVersion(expectedVersion);
        String cleanReason = reason == null ? "" : reason.strip();
        if (cleanReason.isEmpty()) { throw new BusinessException("Vui lòng nhập lý do hủy phiếu nháp."); }
        if (cleanReason.length() > 500) { throw new BusinessException("Lý do hủy tối đa 500 ký tự."); }
        GoodsReceipt receipt = receipts.findForUpdate(id).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phiếu nhập."));
        access.receiptBranch(receipt.getBranch().getId(), actor);
        if (!receipt.isDraft()) {
            throw new ConflictException("Chỉ được hủy phiếu đang ở trạng thái Nháp.");
        }
        verifyExpectedVersion(expectedVersion, receipt,
            "Phiếu nhập đã bị thay đổi bởi người khác. Vui lòng tải lại trước khi hủy.");
        Employee employee = employees.findById(actor.employeeId()).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy nhân viên."));
        LocalDateTime now = LocalDateTime.now(clock);
        receipt.setStatus("CANCELLED");
        receipt.setCancelledAt(now);
        receipt.setCancelledBy(employee);
        receipt.setCancelReason(cleanReason);
        receipt.setUpdatedAt(now);
        receipt.setUpdatedBy(employee);
        receipts.flush();
        recordAudit(receipt, "CANCEL", "DRAFT", "CANCELLED", employee, "Hủy phiếu nháp: " + cleanReason);
        return receipt.getId();
    }

    private void requireExpectedVersion(Long expectedVersion) {
        if (expectedVersion == null || expectedVersion < 0) {
            throw new BusinessException("Thiếu thông tin phiên bản phiếu nhập (expectedVersion). Vui lòng tải lại trang trước khi thao tác.");
        }
    }

    private void verifyExpectedVersion(Long expectedVersion, GoodsReceipt receipt, String conflictMessage) {
        if (!expectedVersion.equals(receipt.getVersion())) {
            throw new ConflictException(conflictMessage);
        }
    }

    /**
     * Tính lại SHA-256 canonical content hash trực tiếp từ dữ liệu đã lưu trong DB của phiếu nhập.
     * Chỉ gồm các trường nghiệp vụ (chi nhánh, NCC, ghi chú, dòng sản phẩm, số lượng, đơn giá, danh sách Serial/IMEI).
     * Không bao gồm metadata (chứng từ đính kèm, chữ ký, audit log, timestamp).
     */
    public String computeAuthoritativeContentHash(GoodsReceipt receipt) {
        Map<Long, List<String>> serialByItem = serialsByDraftItem(receipt.getId());
        List<Prepared> prepared = new ArrayList<>();
        int row = 1;
        for (GoodsReceiptItem item : items.findAllByReceiptIdOrderByIdAsc(receipt.getId())) {
            List<String> serialList = item.getProduct().isTracksSerial()
                ? serialByItem.getOrDefault(item.getId(), List.of())
                : List.of();
            prepared.add(new Prepared(row++, item.getProduct(), item.getQuantity(), item.getUnitCost(), serialList));
        }
        return computeContentHash(receipt.getBranch().getId(), receipt.getSupplier().getId(), receipt.getNote(), prepared);
    }

    public ReceiptDraftEditView loadDraftForm(Long id, InventoryActor actor) {
        access.requireInventory(actor);
        GoodsReceipt receipt = receipts.findDetail(id).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phiếu nhập."));
        access.receiptBranch(receipt.getBranch().getId(), actor);
        if (!receipt.isDraft()) {
            throw new BusinessException("Chỉ phiếu ở trạng thái Nháp mới được chỉnh sửa.");
        }
        return new ReceiptDraftEditView(receipt.getId(), receipt.getCode(), receipt.getVersion(), toForm(receipt));
    }

    private Map<Long, List<String>> serialsByDraftItem(Long receiptId) {
        return draftSerials.findAllByReceiptId(receiptId).stream()
            .collect(Collectors.groupingBy(ds -> ds.getReceiptItem().getId(),
                Collectors.mapping(GoodsReceiptDraftSerial::getSerialNo, Collectors.toList())));
    }

    private GoodsReceiptForm toForm(GoodsReceipt receipt) {
        GoodsReceiptForm form = new GoodsReceiptForm();
        form.setBranchId(receipt.getBranch().getId());
        form.setSupplierId(receipt.getSupplier().getId());
        form.setNote(receipt.getNote());
        Map<Long, List<String>> serialByItem = serialsByDraftItem(receipt.getId());
        List<ReceiptLineForm> lineForms = new ArrayList<>();
        for (GoodsReceiptItem item : items.findAllByReceiptIdOrderByIdAsc(receipt.getId())) {
            ReceiptLineForm lf = new ReceiptLineForm();
            lf.setProductId(item.getProduct().getId());
            lf.setUnitCost(item.getUnitCost().stripTrailingZeros().toPlainString());
            if (item.getProduct().isTracksSerial()) {
                lf.setSerialText(String.join("\n", serialByItem.getOrDefault(item.getId(), List.of())));
            } else {
                lf.setQuantity(String.valueOf(item.getQuantity()));
            }
            lineForms.add(lf);
        }
        form.setLines(lineForms);
        return form;
    }

    private void saveDraftLines(GoodsReceipt receipt, List<Prepared> prepared) {
        for (Prepared line : prepared) {
            GoodsReceiptItem item = new GoodsReceiptItem();
            item.setReceipt(receipt); item.setProduct(line.product()); item.setQuantity(line.quantity()); item.setUnitCost(line.unitCost());
            item = items.save(item);
            if (line.product().isTracksSerial()) {
                for (String serialNo : line.serials()) {
                    GoodsReceiptDraftSerial ds = new GoodsReceiptDraftSerial();
                    ds.setReceiptItem(item);
                    ds.setSerialNo(serialNo);
                    draftSerials.save(ds);
                }
            }
        }
    }

    private void recordAudit(GoodsReceipt receipt, String action, String prevStatus, String newStatus, Employee actor, String summary) {
        GoodsReceiptAuditLog log = new GoodsReceiptAuditLog();
        log.setReceipt(receipt);
        log.setAction(action);
        log.setPreviousStatus(prevStatus);
        log.setNewStatus(newStatus);
        log.setReceiptVersion(receipt.getVersion() == null ? 0L : receipt.getVersion());
        log.setActor(actor);
        log.setSummary(summary != null && summary.length() > 500 ? summary.substring(0, 500) : summary);
        log.setCreatedAt(LocalDateTime.now(clock));
        auditLogs.save(log);
    }

    static String computeContentHash(Long branchId, Long supplierId, String note, List<Prepared> prepared) {
        StringBuilder sb = new StringBuilder();
        sb.append(branchId).append('|').append(supplierId).append('|').append(note == null ? "" : note.strip());
        prepared.stream().sorted(Comparator.comparing(p -> p.product().getId())).forEach(p -> {
            sb.append('\n').append(p.product().getId()).append('|').append(p.quantity()).append('|')
              .append(p.unitCost().stripTrailingZeros().toPlainString()).append('|')
              .append(p.serials().stream().sorted().collect(Collectors.joining(",")));
        });
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(sb.toString().getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(64);
            for (byte b : digest) hex.append(String.format("%02x", b));
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private BigDecimal parseCost(String value, int row, List<String> errors) {
        try {
            BigDecimal cost = new BigDecimal(value == null ? "" : value.strip());
            return com.dienmay.common.money.WholeMoneyValidator.nonNegative(cost, "Đơn giá nhập");
        } catch (NumberFormatException exception) {
            errors.add("Dòng " + row + ": đơn giá phải là số nguyên đồng không âm, tối đa 13 chữ số.");
            return BigDecimal.ZERO;
        } catch (BusinessException exception) {
            errors.add("Dòng " + row + ": " + exception.getMessage());
            return BigDecimal.ZERO;
        }
    }

    public Page<ReceiptSummary> search(Long branchId, Long supplierId, LocalDate from, LocalDate to, Pageable pageable, InventoryActor actor) {
        return search(branchId, supplierId, null, from, to, pageable, actor);
    }

    public Page<ReceiptSummary> search(Long branchId, Long supplierId, String status, LocalDate from, LocalDate to, Pageable pageable, InventoryActor actor) {
        Long scope = access.branch(branchId, actor, false);
        if (from != null && to != null && from.isAfter(to)) { throw new BusinessException("Ngày bắt đầu phải trước hoặc bằng ngày kết thúc."); }
        String normalizedStatus = (status == null || status.isBlank()) ? null : status.strip().toUpperCase(Locale.ROOT);
        if (normalizedStatus != null && !Set.of("DRAFT", "COMPLETED", "CANCELLED").contains(normalizedStatus)) {
            throw new BusinessException("Trạng thái phiếu nhập không hợp lệ.");
        }
        return receipts.search(scope, supplierId, normalizedStatus, from == null ? null : from.atStartOfDay(),
                to == null ? null : to.plusDays(1).atStartOfDay(), pageable).map(this::summary);
    }

    public ReceiptDetail getById(Long id, InventoryActor actor) {
        access.requireInventory(actor);
        GoodsReceipt receipt = receipts.findDetail(id).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phiếu nhập."));
        access.receiptBranch(receipt.getBranch().getId(), actor);
        Map<Long, List<ReceiptSerialView>> numbers;
        if (receipt.isCompleted()) {
            numbers = serials.findReceiptSerials(id).stream().collect(Collectors.groupingBy(ReceiptSerialView::productId));
        } else {
            numbers = draftSerials.findAllByReceiptId(id).stream()
                    .collect(Collectors.groupingBy(ds -> ds.getReceiptItem().getProduct().getId(),
                            Collectors.mapping(ds -> new ReceiptSerialView(ds.getReceiptItem().getProduct().getId(), ds.getSerialNo(), null), Collectors.toList())));
        }
        List<ReceiptItemView> views = items.findAllByReceiptIdOrderByIdAsc(id).stream().map(item ->
                new ReceiptItemView(item.getProduct().getId(), item.getProduct().getSku(), item.getProduct().getName(),
                        item.getQuantity(), item.getUnitCost(), numbers.getOrDefault(item.getProduct().getId(), List.of()))).toList();
        BigDecimal total = views.stream().map(item -> item.unitCost().multiply(BigDecimal.valueOf(item.quantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        List<ReceiptAuditView> logs = auditLogs.findAllByReceiptIdOrderByCreatedAtDescIdDesc(id).stream()
                    .map(l -> new ReceiptAuditView(l.getAction(), l.getPreviousStatus(), l.getNewStatus(),
                            l.getReceiptVersion(), l.getActor().getFullName(), l.getSummary(), l.getCreatedAt())).toList();
        return new ReceiptDetail(summary(receipt), receipt.getNote(), views, total, receipt.getContentHash(),
                receipt.getCompletedAt(), receipt.getCompletedBy() == null ? null : receipt.getCompletedBy().getFullName(),
                receipt.getCancelledAt(), receipt.getCancelledBy() == null ? null : receipt.getCancelledBy().getFullName(),
                receipt.getCancelReason(), logs);
    }

    private ReceiptSummary summary(GoodsReceipt receipt) {
        return new ReceiptSummary(receipt.getId(), receipt.getCode(), receipt.getSupplier().getName(),
                receipt.getBranch().getId(), receipt.getBranch().getName(), receipt.getCreatedBy().getFullName(),
                receipt.getCreatedAt(), receipt.getStatus(), receipt.getVersion());
    }
}
