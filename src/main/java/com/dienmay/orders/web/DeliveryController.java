package com.dienmay.orders.web;

import com.dienmay.auth.AppUserDetails;
import com.dienmay.orders.service.*;
import com.dienmay.sales.security.SalesActor;
import com.dienmay.common.exception.BusinessException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.math.BigDecimal;

@Controller @RequestMapping("/delivery")
public class DeliveryController {
    private final DeliveryQueryService queries;private final StaffOrderService service;
    public DeliveryController(DeliveryQueryService queries,StaffOrderService service){this.queries=queries;this.service=service;}
    @GetMapping public String list(@RequestParam(defaultValue="waiting") String tab,@RequestParam(defaultValue="0") int page,@AuthenticationPrincipal AppUserDetails user,Model model){
        tab=DeliveryQueryService.tab(tab);model.addAttribute("tab",tab);model.addAttribute("result",queries.search(tab,page,SalesActor.from(user)));return "delivery/list";
    }
    @GetMapping("/{id}") public String detail(@PathVariable Long id,@AuthenticationPrincipal AppUserDetails user,Model model){model.addAttribute("order",queries.detail(id,SalesActor.from(user)));return "delivery/detail";}
    public static class Action {
        private Long version;private BigDecimal cashReceived;private boolean delivered;
        public Long getVersion(){return version;}public void setVersion(Long value){version=value;}
        public BigDecimal getCashReceived(){return cashReceived;}public void setCashReceived(BigDecimal value){cashReceived=value;}
        public boolean isDelivered(){return delivered;}public void setDelivered(boolean value){delivered=value;}
    }
    @PostMapping("/{id}/{action:claim|complete}") public String act(@PathVariable Long id,@PathVariable String action,@ModelAttribute Action form,BindingResult errors,@AuthenticationPrincipal AppUserDetails user,RedirectAttributes flash){
        if(errors.hasErrors())flash.addFlashAttribute("error","Thông tin thao tác hoặc số tiền không hợp lệ.");
        else if("complete".equals(action)&&!form.delivered)flash.addFlashAttribute("error","Vui lòng xác nhận đã bàn giao đủ hàng và thu COD nếu có.");
        else try{
            if("claim".equals(action)){service.claimDelivery(id,form.version,SalesActor.from(user));flash.addFlashAttribute("success","Đã nhận giao đơn. Bạn có thể xem trong mục Đang giao của tôi.");}
            else{service.completeDelivery(id,form.version,form.cashReceived,SalesActor.from(user));flash.addFlashAttribute("success","Đã giao thành công. Hóa đơn, bảo hành và điểm thưởng đã được cập nhật.");}
        }catch(BusinessException|OptimisticLockingFailureException error){flash.addFlashAttribute("error",error instanceof BusinessException?error.getMessage():"Đơn đã thay đổi. Vui lòng tải lại.");}
        // Trở về danh sách để khi người khác nhận đơn trước không chuyển đến trang chi tiết mất quyền.
        return "redirect:/delivery?tab="+("claim".equals(action)?"mine":"history");
    }
}
