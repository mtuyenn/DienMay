package com.dienmay.loyalty.web;

import com.dienmay.common.exception.BusinessException;
import com.dienmay.customer.auth.CustomerUserDetails;
import com.dienmay.loyalty.service.LoyaltyService;
import com.dienmay.loyalty.dto.RewardDeliveryForm;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/account/points")
public class LoyaltyController {
    private final LoyaltyService loyalty;
    public LoyaltyController(LoyaltyService loyalty){this.loyalty=loyalty;}
    @GetMapping
    public String account(@AuthenticationPrincipal CustomerUserDetails user,Model model){
        model.addAttribute("loyalty",loyalty.account(user.getCustomerId()));model.addAttribute("ownedVouchers",loyalty.wallet(user.getCustomerId()));return "loyalty/account";
    }
    @GetMapping("/redeem/{rewardId}")
    public String checkout(@AuthenticationPrincipal CustomerUserDetails user,@PathVariable long rewardId,Model model){
        var checkout=loyalty.checkout(user.getCustomerId(),rewardId);
        model.addAttribute("reward",checkout.reward());model.addAttribute("balance",checkout.balance());
        if(!model.containsAttribute("deliveryForm"))model.addAttribute("deliveryForm",checkout.deliveryForm());
        return "loyalty/checkout";
    }
    @PostMapping("/redeem")
    public String redeem(@AuthenticationPrincipal CustomerUserDetails user,@RequestParam long rewardId,
                         @RequestParam String requestToken,@ModelAttribute("deliveryForm") RewardDeliveryForm form,RedirectAttributes flash){
        try{long id=loyalty.redeem(user.getCustomerId(),rewardId,requestToken,form);flash.addFlashAttribute("success","Đã đổi quà #"+id+". "+("VOUCHER".equals(form.getDeliveryMethod())?"Voucher đã vào ví của bạn. Chọn mã ở bước thanh toán.":("DELIVERY".equals(form.getDeliveryMethod())?"Quà sẽ được giao miễn phí đến địa chỉ bạn đã đăng ký.":"Vui lòng nhận quà tại cửa hàng.")));}
        catch(BusinessException error){flash.addFlashAttribute("error",error.getMessage());flash.addFlashAttribute("deliveryForm",form);return "redirect:/account/points/redeem/"+rewardId;}
        return "redirect:/account/points";
    }
    @PostMapping("/{id}/cancel")
    public String cancel(@AuthenticationPrincipal CustomerUserDetails user,@PathVariable long id,RedirectAttributes flash){
        try{loyalty.cancel(user.getCustomerId(),id);flash.addFlashAttribute("success","Đã hủy đổi quà và hoàn lại điểm.");}
        catch(BusinessException error){flash.addFlashAttribute("error",error.getMessage());}
        return "redirect:/account/points";
    }
    @PostMapping("/{id}/received")
    public String received(@AuthenticationPrincipal CustomerUserDetails user,@PathVariable long id,RedirectAttributes flash){
        try{loyalty.confirmReceived(user.getCustomerId(),id);flash.addFlashAttribute("success","Đã xác nhận nhận quà. Cảm ơn bạn đã đồng hành cùng cửa hàng!");}
        catch(BusinessException error){flash.addFlashAttribute("error",error.getMessage());}
        return "redirect:/account/points";
    }
}
