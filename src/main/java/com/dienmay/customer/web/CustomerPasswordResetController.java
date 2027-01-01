package com.dienmay.customer.web;

import com.dienmay.common.exception.BusinessException;
import com.dienmay.customer.service.CustomerPasswordResetService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class CustomerPasswordResetController {
    private static final String NEUTRAL_SENT_MESSAGE =
            "Nếu thông tin khớp với tài khoản có email hợp lệ đã đăng ký, chúng tôi đã gửi liên kết đặt lại mật khẩu tới email của bạn. "
            + "Vui lòng kiểm tra hộp thư đến (kể cả mục Spam/Quảng cáo). "
            + "Nếu bạn đăng ký chỉ bằng số điện thoại chưa có email, vui lòng gọi Hotline 1900 0000 để được hỗ trợ.";

    private final CustomerPasswordResetService resets;

    public CustomerPasswordResetController(CustomerPasswordResetService resets) {
        this.resets = resets;
    }

    @GetMapping("/customer/forgot-password")
    public String forgotForm(HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return "customer/forgot-password";
    }

    @PostMapping("/customer/forgot-password")
    public String requestReset(@RequestParam(name = "identifier", required = false) String identifier,
                               HttpServletRequest request,
                               RedirectAttributes flash) {
        try {
            resets.requestReset(identifier, request.getRemoteAddr());
            flash.addFlashAttribute("resetRequested", true);
            flash.addFlashAttribute("resetMessage", NEUTRAL_SENT_MESSAGE);
        } catch (BusinessException error) {
            flash.addFlashAttribute("error", error.getMessage());
            flash.addFlashAttribute("identifier", identifier);
        }
        return "redirect:/customer/forgot-password";
    }

    @GetMapping("/customer/reset-password")
    public String resetForm(@RequestParam(name = "token", required = false) String token,
                            Model model,
                            HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        boolean valid = resets.isTokenValid(token);
        model.addAttribute("tokenValid", valid);
        model.addAttribute("token", valid ? token.strip() : "");
        return "customer/reset-password";
    }

    @PostMapping("/customer/reset-password")
    public String completeReset(@RequestParam(name = "token", required = false) String token,
                                @RequestParam(name = "password", required = false) String password,
                                @RequestParam(name = "confirmPassword", required = false) String confirmPassword,
                                Model model,
                                HttpServletResponse response,
                                RedirectAttributes flash) {
        response.setHeader("Cache-Control", "no-store");
        try {
            resets.resetPassword(token, password, confirmPassword);
            flash.addFlashAttribute("success", "Đặt lại mật khẩu thành công. Vui lòng đăng nhập bằng mật khẩu mới.");
            return "redirect:/customer/login";
        } catch (BusinessException error) {
            boolean valid = resets.isTokenValid(token);
            model.addAttribute("tokenValid", valid);
            model.addAttribute("token", valid && token != null ? token.strip() : "");
            model.addAttribute("error", error.getMessage());
            return "customer/reset-password";
        }
    }
}
