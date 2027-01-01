package com.dienmay.inventory.service;

import com.dienmay.common.exception.*;
import com.dienmay.inventory.entity.*;
import com.dienmay.inventory.repository.*;
import com.dienmay.inventory.security.*;
import com.dienmay.organization.entity.Employee;
import com.dienmay.organization.repository.EmployeeRepository;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@Transactional(readOnly = true)
public class GoodsReceiptEvidenceService {
    public static final int MAX_ATTACHMENTS_PER_RECEIPT = 10;
    private final GoodsReceiptRepository receipts;
    private final GoodsReceiptAttachmentRepository attachments;
    private final GoodsReceiptSignatureRepository signatures;
    private final GoodsReceiptAuditLogRepository auditLogs;
    private final EmployeeRepository employees;
    private final InventoryAccess access;
    private final PrivateEvidenceStorage storage;
    private final GoodsReceiptService receiptService;
    private final Clock clock;

    public GoodsReceiptEvidenceService(GoodsReceiptRepository receipts,
            GoodsReceiptAttachmentRepository attachments, GoodsReceiptSignatureRepository signatures,
            GoodsReceiptAuditLogRepository auditLogs, EmployeeRepository employees,
            InventoryAccess access, PrivateEvidenceStorage storage,
            GoodsReceiptService receiptService, Clock clock) {
        this.receipts = receipts; this.attachments = attachments; this.signatures = signatures;
        this.auditLogs = auditLogs; this.employees = employees; this.access = access;
        this.storage = storage; this.receiptService = receiptService; this.clock = clock;
    }

    public record AttachmentView(Long id, String kind, String originalName, String contentType,
                                 long sizeBytes, String note, String uploadedByName, LocalDateTime uploadedAt) {}

    public record SignatureView(Long id, String signerRole, String signerName, String employeeName,
                                String contentHash, long receiptVersion, LocalDateTime signedAt,
                                boolean valid, LocalDateTime invalidatedAt, String invalidationReason) {}

    public record BinaryPayload(byte[] bytes, String contentType, String safeFileName) {}

    public List<AttachmentView> listAttachments(Long receiptId, InventoryActor actor) {
        access.requireInventory(actor);
        GoodsReceipt receipt = receipts.findDetail(receiptId).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phiếu nhập."));
        access.receiptBranch(receipt.getBranch().getId(), actor);
        return attachments.findAllByReceiptIdOrderByUploadedAtDescIdDesc(receiptId).stream()
            .map(a -> new AttachmentView(a.getId(), a.getKind(), a.getOriginalName(), a.getContentType(),
                a.getSizeBytes(), a.getNote(), a.getUploadedBy().getFullName(), a.getUploadedAt())).toList();
    }

    public List<SignatureView> listSignatures(Long receiptId, InventoryActor actor) {
        access.requireInventory(actor);
        GoodsReceipt receipt = receipts.findDetail(receiptId).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phiếu nhập."));
        access.receiptBranch(receipt.getBranch().getId(), actor);
        return signatures.findAllByReceiptIdOrderBySignedAtDescIdDesc(receiptId).stream()
            .map(s -> new SignatureView(s.getId(), s.getSignerRole(), s.getSignerName(),
                s.getEmployee() == null ? null : s.getEmployee().getFullName(),
                s.getContentHash(), s.getReceiptVersion(), s.getSignedAt(),
                s.isValid() && Objects.equals(s.getContentHash(), receipt.getContentHash()),
                s.getInvalidatedAt(), s.getInvalidationReason())).toList();
    }

    @Transactional
    public Long uploadAttachment(Long receiptId, String kind, MultipartFile file, String note, InventoryActor actor) {
        access.requireInventory(actor);
        GoodsReceipt receipt = receipts.findForUpdate(receiptId).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phiếu nhập."));
        access.receiptBranch(receipt.getBranch().getId(), actor);
        if (!receipt.isDraft()) {
            throw new BusinessException("Chỉ được tải ảnh/chứng từ khi phiếu đang ở trạng thái Nháp.");
        }
        if (attachments.countByReceiptId(receiptId) >= MAX_ATTACHMENTS_PER_RECEIPT) {
            throw new BusinessException("Mỗi phiếu nhập tối đa " + MAX_ATTACHMENTS_PER_RECEIPT + " tệp đính kèm.");
        }
        String normKind = kind == null ? "PHOTO" : kind.strip().toUpperCase(Locale.ROOT);
        if (!Set.of("PHOTO", "DOCUMENT").contains(normKind)) {
            throw new BusinessException("Loại đính kèm phải là PHOTO hoặc DOCUMENT.");
        }
        String cleanNote = note == null ? null : note.strip();
        if (cleanNote != null && cleanNote.length() > 500) {
            throw new BusinessException("Ghi chú đính kèm tối đa 500 ký tự.");
        }
        Employee uploader = employees.findById(actor.employeeId()).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy nhân viên."));
        boolean allowPdf = "DOCUMENT".equals(normKind);
        var stored = storage.storeAttachment(receiptId, file, allowPdf);
        String safeOrig = sanitizeDisplayName(file.getOriginalFilename(), stored.contentType());

        GoodsReceiptAttachment att = new GoodsReceiptAttachment();
        att.setReceipt(receipt);
        att.setKind(normKind);
        att.setStorageKey(stored.storageKey());
        att.setOriginalName(safeOrig);
        att.setContentType(stored.contentType());
        att.setSizeBytes(stored.sizeBytes());
        att.setNote(cleanNote == null || cleanNote.isEmpty() ? null : cleanNote);
        att.setUploadedBy(uploader);
        att.setUploadedAt(LocalDateTime.now(clock));
        att = attachments.saveAndFlush(att);
        logAudit(receipt, "UPLOAD_ATTACHMENT", uploader, "Đính kèm " + normKind + ": " + safeOrig);
        return att.getId();
    }

    @Transactional
    public void deleteAttachment(Long receiptId, Long attachmentId, InventoryActor actor) {
        access.requireInventory(actor);
        GoodsReceipt receipt = receipts.findForUpdate(receiptId).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phiếu nhập."));
        access.receiptBranch(receipt.getBranch().getId(), actor);
        if (!receipt.isDraft()) {
            throw new BusinessException("Không được xóa tệp đính kèm của phiếu đã hoàn tất hoặc đã hủy.");
        }
        GoodsReceiptAttachment att = attachments.findById(attachmentId)
            .filter(a -> a.getReceipt().getId().equals(receiptId))
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tệp đính kèm."));
        Employee actorEmp = employees.findById(actor.employeeId()).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy nhân viên."));
        String key = att.getStorageKey();
        String name = att.getOriginalName();
        attachments.delete(att);
        attachments.flush();
        storage.deleteAfterCommit(key);
        logAudit(receipt, "DELETE_ATTACHMENT", actorEmp, "Xóa tệp đính kèm: " + name);
    }

    public BinaryPayload loadAttachmentContent(Long receiptId, Long attachmentId, InventoryActor actor) {
        access.requireInventory(actor);
        GoodsReceipt receipt = receipts.findDetail(receiptId).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phiếu nhập."));
        access.receiptBranch(receipt.getBranch().getId(), actor);
        GoodsReceiptAttachment att = attachments.findById(attachmentId)
            .filter(a -> a.getReceipt().getId().equals(receiptId))
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tệp đính kèm."));
        return new BinaryPayload(storage.read(att.getStorageKey()), att.getContentType(), asciiHeaderFilename(att.getOriginalName(), att.getContentType()));
    }

    @Transactional
    public Long saveSignature(Long receiptId, String role, String signerName, String dataUrlPng,
                              Long expectedVersion, String expectedContentHash, InventoryActor actor) {
        access.requireInventory(actor);
        if (expectedVersion == null || expectedVersion < 0) {
            throw new BusinessException("Thiếu thông tin phiên bản phiếu nhập để ký xác nhận. Vui lòng tải lại phiếu, kiểm tra nội dung và ký lại.");
        }
        String normClientHash = expectedContentHash == null ? "" : expectedContentHash.strip().toLowerCase(Locale.ROOT);
        if (!normClientHash.matches("^[0-9a-f]{64}$")) {
            throw new BusinessException("Thiếu hoặc sai định dạng mã băm nội dung phiếu để ký xác nhận. Vui lòng tải lại phiếu, kiểm tra nội dung và ký lại.");
        }
        GoodsReceipt receipt = receipts.findForUpdate(receiptId).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phiếu nhập."));
        access.receiptBranch(receipt.getBranch().getId(), actor);
        if (!receipt.isDraft()) {
            throw new ConflictException("Chỉ được ký xác nhận khi phiếu đang ở trạng thái Nháp; phiếu đã hoàn tất hoặc đã hủy không thể thay đổi chữ ký.");
        }
        // Tự tính lại canonical content hash từ dữ liệu có thẩm quyền trong DB (không tin hash từ client).
        String authoritativeHash = receiptService.computeAuthoritativeContentHash(receipt);
        long currentVersion = receipt.getVersion() == null ? 0L : receipt.getVersion();
        if (!expectedVersion.equals(currentVersion)
                || !normClientHash.equals(authoritativeHash)
                || !Objects.equals(receipt.getContentHash(), authoritativeHash)) {
            throw new ConflictException("Nội dung hoặc phiên bản phiếu nhập đã thay đổi sau khi bạn mở trang. Vui lòng tải lại phiếu, đọc lại nội dung và ký lại.");
        }
        String normRole = role == null ? "" : role.strip().toUpperCase(Locale.ROOT);
        if (!Set.of("DELIVERER", "RECEIVER").contains(normRole)) {
            throw new BusinessException("Vai trò ký phải là DELIVERER hoặc RECEIVER.");
        }
        Employee actorEmp = employees.findById(actor.employeeId()).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy nhân viên."));
        String cleanName = signerName == null ? "" : signerName.strip();
        if ("RECEIVER".equals(normRole)) {
            cleanName = actorEmp.getFullName(); // Người nhận gắn chặt với tài khoản nhân viên đang đăng nhập.
        } else if (cleanName.isEmpty() || cleanName.length() > 150) {
            throw new BusinessException("Vui lòng nhập họ tên người giao hàng (1–150 ký tự).");
        }
        // Chỉ ghi file PNG chữ ký sau khi mọi kiểm tra quyền, phiên bản và hash đã đạt.
        var stored = storage.storeSignaturePng(receiptId, dataUrlPng);
        LocalDateTime now = LocalDateTime.now(clock);
        signatures.invalidateActiveByRole(receiptId, normRole, now, "Đã thay thế bằng chữ ký mới.");

        GoodsReceiptSignature sig = new GoodsReceiptSignature();
        sig.setReceipt(receipt);
        sig.setSignerRole(normRole);
        sig.setSignerName(cleanName);
        if ("RECEIVER".equals(normRole)) sig.setEmployee(actorEmp);
        sig.setStorageKey(stored.storageKey());
        sig.setContentHash(authoritativeHash);
        sig.setReceiptVersion(currentVersion);
        sig.setSignedAt(now);
        sig = signatures.saveAndFlush(sig);
        logAudit(receipt, "SIGN_" + normRole, actorEmp, "Ký xác nhận (" + normRole + "): " + cleanName + " [hash=" + authoritativeHash.substring(0, 12) + "]");
        return sig.getId();
    }

    public BinaryPayload loadSignatureContent(Long receiptId, Long signatureId, InventoryActor actor) {
        access.requireInventory(actor);
        GoodsReceipt receipt = receipts.findDetail(receiptId).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phiếu nhập."));
        access.receiptBranch(receipt.getBranch().getId(), actor);
        GoodsReceiptSignature sig = signatures.findById(signatureId)
            .filter(s -> s.getReceipt().getId().equals(receiptId))
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chữ ký."));
        return new BinaryPayload(storage.read(sig.getStorageKey()), "image/png", "signature-" + sig.getId() + ".png");
    }

    private void logAudit(GoodsReceipt receipt, String action, Employee actor, String summary) {
        GoodsReceiptAuditLog log = new GoodsReceiptAuditLog();
        log.setReceipt(receipt);
        log.setAction(action);
        log.setPreviousStatus(receipt.getStatus());
        log.setNewStatus(receipt.getStatus());
        log.setReceiptVersion(receipt.getVersion() == null ? 0L : receipt.getVersion());
        log.setActor(actor);
        log.setSummary(summary.length() > 500 ? summary.substring(0, 500) : summary);
        log.setCreatedAt(LocalDateTime.now(clock));
        auditLogs.save(log);
    }

    private String sanitizeDisplayName(String original, String contentType) {
        String fallback = "application/pdf".equals(contentType) ? "chung-tu.pdf" : "anh-giao-nhan.jpg";
        if (original == null || original.isBlank()) return fallback;
        String base = original.replace('\\', '/');
        int slash = base.lastIndexOf('/');
        if (slash >= 0) base = base.substring(slash + 1);
        base = base.replaceAll("[\\r\\n\\t\"<>]", "_").strip();
        if (base.isEmpty()) return fallback;
        return base.length() > 200 ? base.substring(0, 200) : base;
    }

    private String asciiHeaderFilename(String name, String contentType) {
        String safe = name.replaceAll("[^A-Za-z0-9._-]", "_");
        if (safe.isBlank()) return "application/pdf".equals(contentType) ? "document.pdf" : "evidence.bin";
        return safe;
    }
}
