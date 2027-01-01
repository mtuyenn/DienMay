package com.dienmay.inventory.web;

import com.dienmay.common.exception.BusinessException;
import com.dienmay.common.exception.ConflictException;
import com.dienmay.inventory.security.CurrentInventoryUser;
import com.dienmay.inventory.security.InventoryActor;
import com.dienmay.inventory.service.GoodsReceiptEvidenceService;
import com.dienmay.inventory.service.GoodsReceiptService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/inventory/receipts/{receiptId}")
public class GoodsReceiptEvidenceController {
    private final GoodsReceiptEvidenceService evidence;
    private final GoodsReceiptService receipts;
    private final CurrentInventoryUser current;

    public GoodsReceiptEvidenceController(GoodsReceiptEvidenceService evidence, GoodsReceiptService receipts,
            CurrentInventoryUser current) {
        this.evidence = evidence;
        this.receipts = receipts;
        this.current = current;
    }

    @PostMapping("/attachments")
    public String upload(@PathVariable Long receiptId,
                         @RequestParam(defaultValue = "PHOTO") String kind,
                         @RequestParam("file") MultipartFile file,
                         @RequestParam(required = false) String note,
                         RedirectAttributes flash) {
        try {
            evidence.uploadAttachment(receiptId, kind, file, note, current.get());
            flash.addFlashAttribute("success", "Đã tải lên tệp đính kèm an toàn.");
        } catch (BusinessException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/inventory/receipts/" + receiptId;
    }

    @PostMapping("/attachments/{attachmentId}/delete")
    public String delete(@PathVariable Long receiptId, @PathVariable Long attachmentId, RedirectAttributes flash) {
        try {
            evidence.deleteAttachment(receiptId, attachmentId, current.get());
            flash.addFlashAttribute("success", "Đã xóa tệp đính kèm.");
        } catch (BusinessException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/inventory/receipts/" + receiptId;
    }

    @GetMapping("/attachments/{attachmentId}")
    public ResponseEntity<byte[]> viewAttachment(@PathVariable Long receiptId, @PathVariable Long attachmentId) {
        var payload = evidence.loadAttachmentContent(receiptId, attachmentId, current.get());
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_TYPE, payload.contentType())
            .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + payload.safeFileName() + "\"")
            .header("X-Content-Type-Options", "nosniff")
            .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
            .body(payload.bytes());
    }

    @PostMapping("/signatures")
    public String sign(@PathVariable Long receiptId,
                       @RequestParam String role,
                       @RequestParam(required = false) String signerName,
                       @RequestParam String signatureData,
                       @RequestParam(required = false) Long expectedVersion,
                       @RequestParam(required = false) String expectedContentHash,
                       Model model,
                       RedirectAttributes flash,
                       HttpServletResponse response) {
        InventoryActor actor = current.get();
        try {
            evidence.saveSignature(receiptId, role, signerName, signatureData, expectedVersion, expectedContentHash, actor);
            flash.addFlashAttribute("success", "Đã lưu chữ ký xác nhận giao nhận.");
            return "redirect:/inventory/receipts/" + receiptId;
        } catch (ConflictException ex) {
            response.setStatus(HttpServletResponse.SC_CONFLICT);
            populateDetailOnError(receiptId, actor, model, ex.getMessage());
            return "inventory/receipts/detail";
        } catch (BusinessException ex) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            populateDetailOnError(receiptId, actor, model, ex.getMessage());
            return "inventory/receipts/detail";
        }
    }

    private void populateDetailOnError(Long receiptId, InventoryActor actor, Model model, String errorMessage) {
        model.addAttribute("error", errorMessage);
        ReceiptDetailModel.populate(model, receipts.getById(receiptId, actor),
            evidence.listAttachments(receiptId, actor), evidence.listSignatures(receiptId, actor));
    }

    @GetMapping("/signatures/{signatureId}")
    public ResponseEntity<byte[]> viewSignature(@PathVariable Long receiptId, @PathVariable Long signatureId) {
        var payload = evidence.loadSignatureContent(receiptId, signatureId, current.get());
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_TYPE, payload.contentType())
            .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + payload.safeFileName() + "\"")
            .header("X-Content-Type-Options", "nosniff")
            .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
            .body(payload.bytes());
    }
}
