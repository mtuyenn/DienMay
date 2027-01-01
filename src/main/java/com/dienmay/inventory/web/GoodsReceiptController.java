package com.dienmay.inventory.web;

import com.dienmay.inventory.dto.*;
import com.dienmay.inventory.service.*;
import com.dienmay.inventory.security.*;
import com.dienmay.common.exception.BusinessException;
import com.dienmay.common.exception.ConflictException;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.data.domain.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.time.LocalDate;
import java.util.List;

@Controller
@RequestMapping("/inventory/receipts")
public class GoodsReceiptController {
    private final GoodsReceiptService receipts;
    private final SupplierService suppliers;
    private final InventoryChoiceService choices;
    private final CurrentInventoryUser current;
    private final GoodsReceiptEvidenceService evidence;
    public GoodsReceiptController(GoodsReceiptService receipts, SupplierService suppliers, InventoryChoiceService choices,
            CurrentInventoryUser current, GoodsReceiptEvidenceService evidence) {
        this.receipts = receipts; this.suppliers = suppliers; this.choices = choices; this.current = current; this.evidence = evidence;
    }
    @GetMapping
    public String list(@RequestParam(required = false) Long branchId, @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page, Model model) {
        InventoryActor actor = current.get();
        var pageable = com.dienmay.common.pagination.PageRequestFactory.of(Math.max(0,page),10,Sort.by("id").descending());
        try {
            var result = (status == null || status.isBlank())
                ? receipts.search(branchId, supplierId, from, to, pageable, actor)
                : receipts.search(branchId, supplierId, status, from, to, pageable, actor);
            model.addAttribute("receipts", result);
        } catch (BusinessException exception) {
            model.addAttribute("error", exception.getMessage());
            model.addAttribute("receipts", Page.empty(pageable));
        }
        model.addAttribute("branchId", branchId); model.addAttribute("supplierId", supplierId);
        model.addAttribute("status", status);
        model.addAttribute("from", from); model.addAttribute("to", to); common(model, actor, false);
        return "inventory/receipts/list";
    }
    @GetMapping("/new")
    public String add(Model model) {
        InventoryActor actor = current.get();
        if (!model.containsAttribute("form")) { GoodsReceiptForm form = new GoodsReceiptForm(); form.setBranchId(actor.branchId()); model.addAttribute("form", form); }
        model.addAttribute("blankLine", new ReceiptLineForm());
        model.addAttribute("products", choices.products(actor)); common(model, actor, true);
        return "inventory/receipts/form";
    }
    // Biểu mẫu cũ gửi về đường dẫn gốc cũng chỉ được tạo phiếu nháp.
    @PostMapping({"", "/draft"})
    public String createDraft(@ModelAttribute("form") GoodsReceiptForm form, BindingResult binding, RedirectAttributes flash) {
        // Raw quantity/unitCost được service kiểm tra cùng Serial để gom hết lỗi các dòng.
        if (binding.hasErrors()) {
            flash.addFlashAttribute("receiptErrors", binding.getFieldErrors().stream().map(error -> "Thông tin " + error.getField() + " không hợp lệ.").toList());
        } else {
            try {
                Long id = receipts.saveDraft(form, current.get());
                flash.addFlashAttribute("success", "Đã lưu nháp, chưa tăng tồn kho. Hãy kiểm hàng, đính kèm tệp và lưu chữ ký hai bên.");
                return "redirect:/inventory/receipts/" + id;
            } catch (ReceiptValidationException exception) { flash.addFlashAttribute("receiptErrors", exception.getErrors()); }
            catch (BusinessException exception) { flash.addFlashAttribute("receiptErrors", List.of(exception.getMessage())); }
            catch (org.springframework.dao.DataAccessException exception) {
                flash.addFlashAttribute("receiptErrors", List.of("Không thể lưu do dữ liệu thay đổi đồng thời. Phiếu đã rollback; vui lòng kiểm tra và thử lại."));
            }
        }
        flash.addFlashAttribute("form", form);
        flash.addFlashAttribute("error", "Chưa lưu được phiếu nháp. Vui lòng kiểm tra lỗi bên dưới.");
        return "redirect:/inventory/receipts/new";
    }
    @GetMapping("/{id}/edit")
    public String editDraft(@PathVariable Long id, Model model, RedirectAttributes flash) {
        InventoryActor actor = current.get();
        try {
            ReceiptDraftEditView draft = receipts.loadDraftForm(id, actor);
            if (!model.containsAttribute("form")) { model.addAttribute("form", draft.form()); }
            model.addAttribute("draftId", draft.id());
            model.addAttribute("draftCode", draft.code());
            model.addAttribute("draftVersion", draft.version());
            model.addAttribute("completeToken", java.util.UUID.randomUUID().toString());
            model.addAttribute("blankLine", new ReceiptLineForm());
            model.addAttribute("products", choices.products(actor));
            common(model, actor, true);
            return "inventory/receipts/form";
        } catch (BusinessException exception) {
            flash.addFlashAttribute("error", exception.getMessage());
            return "redirect:/inventory/receipts/" + id;
        }
    }
    @PostMapping("/{id}/draft")
    public String updateDraft(@PathVariable Long id, @RequestParam(required = false) Long expectedVersion,
            @ModelAttribute("form") GoodsReceiptForm form, BindingResult binding, Model model,
            RedirectAttributes flash, HttpServletResponse response) {
        InventoryActor actor = current.get();
        if (binding.hasErrors()) {
            flash.addFlashAttribute("receiptErrors", binding.getFieldErrors().stream().map(error -> "Thông tin " + error.getField() + " không hợp lệ.").toList());
        } else if (expectedVersion == null || expectedVersion < 0) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            populateDraftFormError(id, expectedVersion, form, actor, model,
                List.of("Thiếu thông tin phiên bản phiếu nhập (expectedVersion). Vui lòng tải lại trang trước khi lưu."),
                "Thiếu thông tin phiên bản phiếu nhập. Vui lòng tải lại trang để lấy dữ liệu mới nhất.");
            return "inventory/receipts/form";
        } else {
            try {
                receipts.updateDraft(id, form, expectedVersion, actor);
                flash.addFlashAttribute("success", "Đã cập nhật phiếu nhập nháp.");
                return "redirect:/inventory/receipts/" + id;
            } catch (ConflictException exception) {
                response.setStatus(HttpServletResponse.SC_CONFLICT);
                populateDraftFormError(id, expectedVersion, form, actor, model,
                    List.of(exception.getMessage()),
                    "Xung đột phiên bản: " + exception.getMessage());
                return "inventory/receipts/form";
            } catch (ReceiptValidationException exception) { flash.addFlashAttribute("receiptErrors", exception.getErrors()); }
            catch (BusinessException exception) { flash.addFlashAttribute("receiptErrors", List.of(exception.getMessage())); }
            catch (org.springframework.dao.DataAccessException exception) {
                response.setStatus(HttpServletResponse.SC_CONFLICT);
                populateDraftFormError(id, expectedVersion, form, actor, model,
                    List.of("Phiếu nháp đã bị người khác thay đổi đồng thời. Vui lòng tải lại trước khi lưu."),
                    "Xung đột phiên bản: Phiếu nháp đã bị người khác thay đổi đồng thời.");
                return "inventory/receipts/form";
            }
        }
        flash.addFlashAttribute("form", form);
        flash.addFlashAttribute("error", "Chưa cập nhật được phiếu nháp. Vui lòng kiểm tra lỗi bên dưới.");
        return "redirect:/inventory/receipts/" + id + "/edit";
    }
    @PostMapping("/{id}/complete")
    public String completeDraft(@PathVariable Long id, @RequestParam(required = false) Long expectedVersion,
            @RequestParam(required = false) String completeToken, Model model, RedirectAttributes flash,
            HttpServletResponse response) {
        InventoryActor actor = current.get();
        if (expectedVersion == null || expectedVersion < 0) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            model.addAttribute("error", "Thiếu thông tin phiên bản phiếu nhập (expectedVersion). Vui lòng tải lại trang trước khi hoàn tất.");
            populateDetailModel(id, actor, model);
            return "inventory/receipts/detail";
        }
        try {
            receipts.completeDraft(id, expectedVersion, completeToken, actor);
            flash.addFlashAttribute("success", "Đã hoàn tất nhập kho và ghi nhận tồn kho chính thức.");
            return "redirect:/inventory/receipts/" + id;
        } catch (ConflictException exception) {
            response.setStatus(HttpServletResponse.SC_CONFLICT);
            model.addAttribute("error", exception.getMessage());
            populateDetailModel(id, actor, model);
            return "inventory/receipts/detail";
        } catch (ReceiptValidationException exception) {
            flash.addFlashAttribute("receiptErrors", exception.getErrors());
            flash.addFlashAttribute("error", "Không thể hoàn tất phiếu nhập. Vui lòng sửa lỗi trước khi hoàn tất.");
            return "redirect:/inventory/receipts/" + id + "/edit";
        } catch (BusinessException exception) {
            flash.addFlashAttribute("error", exception.getMessage());
            return "redirect:/inventory/receipts/" + id;
        } catch (org.springframework.dao.DataAccessException exception) {
            response.setStatus(HttpServletResponse.SC_CONFLICT);
            model.addAttribute("error", "Không thể hoàn tất do dữ liệu thay đổi đồng thời. Phiếu đã rollback; vui lòng tải lại kiểm tra.");
            populateDetailModel(id, actor, model);
            return "inventory/receipts/detail";
        }
    }
    @PostMapping("/{id}/cancel")
    public String cancelDraft(@PathVariable Long id, @RequestParam(required = false) Long expectedVersion,
            @RequestParam(defaultValue = "") String reason, Model model, RedirectAttributes flash,
            HttpServletResponse response) {
        InventoryActor actor = current.get();
        if (expectedVersion == null || expectedVersion < 0) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            model.addAttribute("error", "Thiếu thông tin phiên bản phiếu nhập (expectedVersion). Vui lòng tải lại trang trước khi hủy.");
            populateDetailModel(id, actor, model);
            return "inventory/receipts/detail";
        }
        try {
            receipts.cancelDraft(id, expectedVersion, reason, actor);
            flash.addFlashAttribute("success", "Đã hủy phiếu nhập nháp.");
            return "redirect:/inventory/receipts/" + id;
        } catch (ConflictException exception) {
            response.setStatus(HttpServletResponse.SC_CONFLICT);
            model.addAttribute("error", exception.getMessage());
            populateDetailModel(id, actor, model);
            return "inventory/receipts/detail";
        } catch (BusinessException exception) {
            flash.addFlashAttribute("error", exception.getMessage());
            return "redirect:/inventory/receipts/" + id;
        } catch (org.springframework.dao.DataAccessException exception) {
            response.setStatus(HttpServletResponse.SC_CONFLICT);
            model.addAttribute("error", "Phiếu đã bị thay đổi đồng thời. Vui lòng tải lại.");
            populateDetailModel(id, actor, model);
            return "inventory/receipts/detail";
        }
    }
    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        populateDetailModel(id, current.get(), model);
        return "inventory/receipts/detail";
    }
    private void populateDraftFormError(Long id, Long submittedVersion, GoodsReceiptForm form, InventoryActor actor,
            Model model, List<String> receiptErrors, String errorMessage) {
        ReceiptDetail currentDetail = receipts.getById(id, actor);
        model.addAttribute("form", form);
        model.addAttribute("draftId", id);
        model.addAttribute("draftCode", currentDetail.receipt().code());
        model.addAttribute("draftVersion", submittedVersion);
        model.addAttribute("completeToken", java.util.UUID.randomUUID().toString());
        model.addAttribute("blankLine", new ReceiptLineForm());
        model.addAttribute("products", choices.products(actor));
        model.addAttribute("receiptErrors", receiptErrors);
        model.addAttribute("error", errorMessage);
        common(model, actor, true);
    }
    private void populateDetailModel(Long id, InventoryActor actor, Model model) {
        ReceiptDetailModel.populate(model, receipts.getById(id, actor),
            evidence.listAttachments(id, actor), evidence.listSignatures(id, actor));
    }
    private void common(Model model, InventoryActor actor, boolean activeOnly) {
        model.addAttribute("isAdmin", actor.hasRole("ADMIN")); model.addAttribute("actor", actor);
        model.addAttribute("branches", choices.branches(actor)); model.addAttribute("suppliers", suppliers.choices(activeOnly, actor));
    }
}
