package com.dienmay.orders.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Lịch sử đơn chỉ dựa trên danh tính khách đã đăng nhập, không suy từ số điện thoại. */
@Controller
public class OrderLookupController {
    @GetMapping("/order-lookup")
    public String page() {
        return "redirect:/account/orders";
    }
}
