package com.dienmay.web;

import com.dienmay.orders.service.OnlineSalesSummary;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class AdminController {
    private final OnlineSalesSummary sales;

    public AdminController(OnlineSalesSummary sales) {
        this.sales = sales;
    }

    @GetMapping("/admin")
    public String index(Model model) {
        model.addAttribute("sales", sales.totals());
        return "admin/index";
    }
}
