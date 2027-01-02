package com.dienmay.loyalty.web;

import com.dienmay.auth.AppUserDetails;
import com.dienmay.common.exception.BusinessException;
import com.dienmay.loyalty.service.LoyaltyService;
import com.dienmay.loyalty.service.RewardCatalogService;
import com.dienmay.loyalty.dto.RewardForm;
import jakarta.validation.Valid;
import com.dienmay.sales.security.SalesActor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/rewards")
public class RewardAdminController {
    private final LoyaltyService loyalty;private final RewardCatalogService catalog;
    public RewardAdminController(LoyaltyService loyalty,RewardCatalogService catalog){this.loyalty=loyalty;this.catalog=catalog;}
    @GetMapping("/new") public String createForm(@AuthenticationPrincipal AppUserDetails user,Model model){model.addAttribute("rewardForm",catalog.newForm(SalesActor.from(user)));return editor(null,user,model);}
    @GetMapping("/catalog/{id}/edit") public String editForm(@PathVariable long id,@AuthenticationPrincipal AppUserDetails user,Model model){var data=catalog.edit(id,SalesActor.from(user));model.addAttribute("rewardForm",data.form());return editor(id,user,model);}
    @PostMapping("/catalog") public String create(@Valid @ModelAttribute("rewardForm") RewardForm form,BindingResult errors,@RequestParam(required=false) MultipartFile photo,@AuthenticationPrincipal AppUserDetails user,Model model,RedirectAttributes flash){
        if(!errors.hasErrors())try{catalog.create(form,photo,SalesActor.from(user));flash.addFlashAttribute("success","Đã thêm quà tặng mới.");return "redirect:/admin/rewards";}
        catch(BusinessException error){errors.reject("reward",error.getMessage());}
        return editor(null,user,model);
    }
    @PostMapping("/catalog/{id}") public String update(@PathVariable long id,@Valid @ModelAttribute("rewardForm") RewardForm form,BindingResult errors,@RequestParam(required=false) MultipartFile photo,@AuthenticationPrincipal AppUserDetails user,Model model,RedirectAttributes flash){
        if(!errors.hasErrors())try{catalog.update(id,form,photo,SalesActor.from(user));flash.addFlashAttribute("success","Đã cập nhật quà tặng.");return "redirect:/admin/rewards";}
        catch(BusinessException error){errors.reject("reward",error.getMessage());}
        return editor(id,user,model);
    }
    @PostMapping("/catalog/{id}/visibility") public String visibility(@PathVariable long id,@RequestParam boolean active,@AuthenticationPrincipal AppUserDetails user,RedirectAttributes flash){
        try{catalog.visibility(id,active,SalesActor.from(user));flash.addFlashAttribute("success",active?"Đã hiện quà trong danh mục đổi điểm.":"Đã ẩn quà khỏi danh mục đổi điểm.");}
        catch(BusinessException error){flash.addFlashAttribute("error",error.getMessage());}return "redirect:/admin/rewards";
    }
    private String editor(Long id,AppUserDetails user,Model model){
        model.addAttribute("rewardId",id);model.addAttribute("editing",id!=null);
        if(id!=null){var data=catalog.edit(id,SalesActor.from(user));model.addAttribute("currentImage",data.imageUrl());model.addAttribute("currentStock",data.stock());}
        return "loyalty/reward-form";
    }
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
