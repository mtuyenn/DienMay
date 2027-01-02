package com.dienmay.loyalty.web;

import com.dienmay.auth.AppUserDetails;
import com.dienmay.common.exception.BusinessException;
import com.dienmay.loyalty.service.LoyaltyService;
import com.dienmay.sales.security.SalesActor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/rewards")
public class RewardAdminController {
    private final LoyaltyService loyalty;
    public RewardAdminController(LoyaltyService loyalty){this.loyalty=loyalty;}
    @GetMapping
    public String index(@AuthenticationPrincipal AppUserDetails user,Model model){
        var actor=SalesActor.from(user);
        model.addAttribute("rewards",loyalty.rewardsForAdmin(actor));
        model.addAttribute("redemptions",loyalty.redemptionsForAdmin(actor));return "loyalty/admin";
    }
    @PostMapping("/{id}/{action:fulfill|cancel}")
    public String process(@PathVariable long id,@PathVariable String action,@AuthenticationPrincipal AppUserDetails user,RedirectAttributes flash){
        try{loyalty.process(id,action,SalesActor.from(user));flash.addFlashAttribute("success","Đã cập nhật lượt đổi quà.");}
        catch(BusinessException error){flash.addFlashAttribute("error",error.getMessage());}
        return "redirect:/admin/rewards";
    }
    @PostMapping("/{id}/ship")
    public String ship(@PathVariable long id,@RequestParam String shippingCarrier,@RequestParam String trackingCode,
                       @AuthenticationPrincipal AppUserDetails user,RedirectAttributes flash){
        try{loyalty.ship(id,shippingCarrier,trackingCode,SalesActor.from(user));flash.addFlashAttribute("success","Đã bàn giao quà cho vận chuyển.");}
        catch(BusinessException error){flash.addFlashAttribute("error",error.getMessage());}
        return "redirect:/admin/rewards";
    }
    @PostMapping("/stock/{id}")
    public String restock(@PathVariable long id,@RequestParam int quantity,@AuthenticationPrincipal AppUserDetails user,RedirectAttributes flash){
        try{loyalty.restock(id,quantity,SalesActor.from(user));flash.addFlashAttribute("success","Đã bổ sung quà tặng.");}
        catch(BusinessException error){flash.addFlashAttribute("error",error.getMessage());}
        return "redirect:/admin/rewards";
    }
}
