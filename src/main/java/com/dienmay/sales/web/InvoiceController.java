package com.dienmay.sales.web;

import com.dienmay.auth.AppUserDetails;
import com.dienmay.sales.dto.InvoiceView;
import org.springframework.data.domain.Page;
import com.dienmay.sales.entity.InvoiceStatus;
import com.dienmay.sales.security.SalesActor;
import com.dienmay.sales.service.InvoiceQueryService;
import com.dienmay.sales.service.ReturnQueryService;
import com.dienmay.common.exception.BusinessException;
import org.springframework.stereotype.Controller;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.ui.Model;
import java.time.LocalDate;

@Controller
@RequestMapping("/pos")
public class InvoiceController {
    private final ReturnQueryService returns;
    private final InvoiceQueryService queries;

    public InvoiceController(ReturnQueryService returns, InvoiceQueryService queries) {
        this.returns = returns;
        this.queries = queries;
    }

    @GetMapping("/invoices")
    public String invoices(@RequestParam(required = false) Long branchId,
                           @RequestParam(required = false) LocalDate from,
                           @RequestParam(required = false) LocalDate to,
                           @RequestParam(required = false) String code,
                           @RequestParam(required = false) String phone,
                           @RequestParam(required = false) InvoiceStatus status,
                           @RequestParam(defaultValue = "0") int page,
                           @AuthenticationPrincipal AppUserDetails user, Model model) {
        var actor = SalesActor.from(user);
        Page<InvoiceView> invoices;
        try {
            invoices = queries.search(branchId, from, to, code, phone, status, page, actor);
        } catch (BusinessException error) {
            model.addAttribute("error", error.getMessage());
            invoices = Page.empty();
        }

        var ids = invoices.getContent().stream().map(InvoiceView::id).toList();
        model.addAttribute("page", invoices);
        model.addAttribute("returnLabels", returns.labels(ids));
        model.addAttribute("branches", queries.branchChoices(actor));
        model.addAttribute("branchId", branchId);
        model.addAttribute("from", from);
        model.addAttribute("to", to);
        model.addAttribute("code", code);
        model.addAttribute("phone", phone);
        model.addAttribute("filterStatus", status);
        return "pos/invoices";
    }

    @GetMapping("/invoices/{id}")
    public String invoice(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails user, Model model) {
        var actor = SalesActor.from(user);
        model.addAttribute("detail", queries.detail(id, actor));
        model.addAttribute("returnLabels", returns.labels(java.util.List.of(id)));
        model.addAttribute("returnScreen", returns.screen(id, actor));
        return "pos/invoice";
    }
}
