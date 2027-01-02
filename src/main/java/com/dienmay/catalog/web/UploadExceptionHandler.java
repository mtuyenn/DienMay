package com.dienmay.catalog.web;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@ControllerAdvice
public class UploadExceptionHandler {
    private static final Pattern RECEIPT_ATTACHMENT_URI = Pattern.compile("^/inventory/receipts/([0-9]+)/attachments/?$");

    @ExceptionHandler({MaxUploadSizeExceededException.class, MultipartException.class})
    public String handleMultipartError(MultipartException exception, HttpServletRequest request, RedirectAttributes flash) {
        String uri = resolveOriginalUri(request);
        Matcher matcher = RECEIPT_ATTACHMENT_URI.matcher(uri);
        if (matcher.matches()) {
            String receiptId = matcher.group(1);
            if (exception instanceof MaxUploadSizeExceededException) {
                flash.addFlashAttribute("error", "Dung lượng tệp vượt quá giới hạn cho phép (tối đa 5MB mỗi tệp, tổng yêu cầu tối đa 6MB). Vui lòng chọn tệp nhỏ hơn.");
            } else {
                flash.addFlashAttribute("error", "Không thể xử lý tệp tải lên. Vui lòng kiểm tra tệp đính kèm và thử lại.");
            }
            return "redirect:/inventory/receipts/" + receiptId;
        }
        flash.addFlashAttribute("error", "Ảnh tối đa 2MB. Vui lòng mở lại form và chọn ảnh nhỏ hơn.");
        if (uri.startsWith("/admin/rewards")) {
            Matcher reward=Pattern.compile("^/admin/rewards/catalog/([0-9]+)/?$").matcher(uri);
            return reward.matches()?"redirect:/admin/rewards/catalog/"+reward.group(1)+"/edit":"redirect:/admin/rewards/new";
        }
        if (uri.startsWith("/admin/catalog/categories")) {
            return "redirect:/admin/catalog/categories";
        }
        return "redirect:/admin/catalog/products";
    }

    private String resolveOriginalUri(HttpServletRequest request) {
        if (request == null) return "";
        for (String attr : new String[]{RequestDispatcher.ERROR_REQUEST_URI, RequestDispatcher.FORWARD_REQUEST_URI}) {
            Object val = request.getAttribute(attr);
            if (val instanceof String s && !s.isBlank()) return s;
        }
        String reqUri = request.getRequestURI();
        return reqUri == null ? "" : reqUri;
    }
}
