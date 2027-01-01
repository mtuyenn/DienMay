package com.dienmay.sales.web;

import com.dienmay.auth.AppUserDetails;
import com.dienmay.common.exception.BusinessException;
import com.dienmay.customer.auth.CustomerUserDetails;
import com.dienmay.sales.dto.InstallmentCreateForm;
import com.dienmay.sales.security.SalesActor;
import com.dienmay.sales.service.InstallmentService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.math.BigDecimal;
import java.util.Map;

@Controller
public class InstallmentController {
    private final InstallmentService installments;

    public InstallmentController(InstallmentService installments) {
        this.installments = installments;
    }

    /** API công khai cho trang sản phẩm Storefront tính thử kỳ hạn trả góp 0%. */
    @GetMapping("/products/installment-preview")
    @ResponseBody
    public ResponseEntity<?> preview(@RequestParam(required = false) BigDecimal amount) {
        if (amount == null || amount.signum() <= 0 || amount.compareTo(new BigDecimal("9999999999999")) > 0) {
            return ResponseEntity.badRequest().body(Map.of("error", "Số tiền sản phẩm không hợp lệ."));
        }
        try {
            return ResponseEntity.ok(installments.simulate(amount));
        } catch (BusinessException error) {
            return ResponseEntity.badRequest().body(Map.of("error", error.getMessage()));
        }
    }

    /** Khách hàng xem danh sách hồ sơ trả góp và lịch thanh toán từng kỳ của mình. */
    @GetMapping("/account/installments")
    public String customerInstallments(@AuthenticationPrincipal CustomerUserDetails user, Model model) {
        model.addAttribute("contracts", installments.listForCustomer(user.getCustomerId()));
        model.addAttribute("vnpayEnabled", installments.isVnpayOnlineAvailable());
        return "storefront/installments/list";
    }

    /** Khách hàng đóng tiền trả trước của hợp đồng trả góp qua cổng VNPAY Sandbox. */
    @PostMapping("/account/installments/{contractId}/down-payment/vnpay")
    public String customerPayDownPaymentVnpay(@PathVariable Long contractId,
                                              @AuthenticationPrincipal CustomerUserDetails user,
                                              jakarta.servlet.http.HttpServletRequest request,
                                              RedirectAttributes flash) {
        try {
            String redirectUrl = installments.initiateCustomerDownPaymentVnpay(
                    contractId, user.getCustomerId(), request.getRemoteAddr());
            return "redirect:" + redirectUrl;
        } catch (BusinessException error) {
            flash.addFlashAttribute("error", error.getMessage());
            return "redirect:/account/installments";
        }
    }

    /** Khách hàng đóng tiền 1 kỳ trả góp qua cổng VNPAY Sandbox. */
    @PostMapping("/account/installments/{contractId}/schedules/{scheduleId}/vnpay")
    public String customerPayScheduleVnpay(@PathVariable Long contractId,
                                           @PathVariable Long scheduleId,
                                           @AuthenticationPrincipal CustomerUserDetails user,
                                           jakarta.servlet.http.HttpServletRequest request,
                                           RedirectAttributes flash) {
        try {
            String redirectUrl = installments.initiateCustomerVnpayPayment(
                    contractId, scheduleId, user.getCustomerId(), request.getRemoteAddr());
            return "redirect:" + redirectUrl;
        } catch (BusinessException error) {
            flash.addFlashAttribute("error", error.getMessage());
            return "redirect:/account/installments";
        }
    }

    /** Kết quả VNPAY Sandbox trả về sau khi khách đóng tiền kỳ trả góp. */
    @GetMapping("/account/installments/vnpay/return")
    public String customerVnpayReturn(@RequestParam Map<String, String> params,
                                      @AuthenticationPrincipal CustomerUserDetails user,
                                      RedirectAttributes flash) {
        try {
            var updated = installments.completeCustomerVnpayReturn(params, user.getCustomerId());
            flash.addFlashAttribute("success", "Thanh toán kỳ trả góp qua VNPAY thành công cho hợp đồng " + updated.contractCode() + "!");
        } catch (BusinessException error) {
            flash.addFlashAttribute("error", error.getMessage());
        }
        return "redirect:/account/installments";
    }

    /** Khách hàng gửi yêu cầu đăng ký mua trả góp 0% ngay từ trang chi tiết sản phẩm. */
    @PostMapping("/account/installments/apply")
    public String customerApply(@RequestParam Long productId,
                                @RequestParam Long planId,
                                @RequestParam String idCardLast4,
                                @RequestParam(required = false) String note,
                                @AuthenticationPrincipal CustomerUserDetails user,
                                RedirectAttributes flash) {
        try {
            var created = installments.applyByCustomer(productId, planId, idCardLast4, note, user.getCustomerId());
            flash.addFlashAttribute("success", "Đã gửi đăng ký trả góp " + created.contractCode() + " (chờ quản trị viên duyệt).");
            return "redirect:/account/installments";
        } catch (BusinessException error) {
            flash.addFlashAttribute("error", error.getMessage());
            return "redirect:/products/" + productId;
        }
    }

    @GetMapping("/pos/installments")
    public String page(@AuthenticationPrincipal AppUserDetails user, Model model) {
        var actor = SalesActor.from(user);
        model.addAttribute("plans", installments.activePlans());
        model.addAttribute("contracts", installments.listContracts(actor));
        model.addAttribute("canApprove", actor.hasRole("ADMIN"));
        model.addAttribute("createForm", new InstallmentCreateForm());
        return "pos/installments";
    }

    @PostMapping("/pos/installments")
    public String create(@ModelAttribute("createForm") InstallmentCreateForm form,
                         @AuthenticationPrincipal AppUserDetails user,
                         RedirectAttributes flash) {
        try {
            var created = installments.createContract(form, SalesActor.from(user));
            flash.addFlashAttribute("success", "Đã tạo hồ sơ trả góp " + created.contractCode() + " (chờ quản trị viên duyệt).");
        } catch (BusinessException error) {
            flash.addFlashAttribute("error", error.getMessage());
        }
        return "redirect:/pos/installments";
    }

    @PostMapping("/pos/installments/{id}/approve")
    public String approve(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails user, RedirectAttributes flash) {
        try {
            var c = installments.approveContract(id, SalesActor.from(user));
            flash.addFlashAttribute("success", "Đã duyệt hợp đồng trả góp " + c.contractCode() + ".");
        } catch (BusinessException error) {
            flash.addFlashAttribute("error", error.getMessage());
        }
        return "redirect:/pos/installments";
    }

    @PostMapping("/pos/installments/{id}/reject")
    public String reject(@PathVariable Long id, @RequestParam(required = false) String reason,
                         @AuthenticationPrincipal AppUserDetails user, RedirectAttributes flash) {
        try {
            var c = installments.rejectContract(id, reason, SalesActor.from(user));
            flash.addFlashAttribute("success", "Đã từ chối hồ sơ trả góp " + c.contractCode() + ".");
        } catch (BusinessException error) {
            flash.addFlashAttribute("error", error.getMessage());
        }
        return "redirect:/pos/installments";
    }

    @PostMapping("/pos/installments/{contractId}/schedules/{scheduleId}/pay")
    public String paySchedule(@PathVariable Long contractId,
                              @PathVariable Long scheduleId,
                              @RequestParam(defaultValue = "CASH") String method,
                              @RequestParam(required = false) String ref,
                              @AuthenticationPrincipal AppUserDetails user,
                              RedirectAttributes flash) {
        try {
            var c = installments.collectInstallment(contractId, scheduleId, method, ref, SalesActor.from(user));
            flash.addFlashAttribute("success", "Đã ghi nhận thu kỳ trả góp cho hợp đồng " + c.contractCode() + " (" + c.status().getLabel() + ").");
        } catch (BusinessException error) {
            flash.addFlashAttribute("error", error.getMessage());
        }
        return "redirect:/pos/installments";
    }
}
