package com.dienmay.orders.web;
import com.dienmay.orders.service.*;
import com.dienmay.orders.entity.*;
import com.dienmay.sales.security.SalesActor;
import com.dienmay.auth.AppUserDetails;
import com.dienmay.common.exception.BusinessException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.validation.BindingResult;
import java.time.*;
import java.math.BigDecimal;
@Controller @RequestMapping("/staff/orders")
public class StaffOrderController {
    private final StaffOrderService service;private final StaffOrderQueryService queries;private final StaffOrderRules rules;
    public StaffOrderController(StaffOrderService service,StaffOrderQueryService queries,StaffOrderRules rules){this.service=service;this.queries=queries;this.rules=rules;}
    @GetMapping public String list(@RequestParam(required=false) Long branchId,@RequestParam(required=false) OrderStatus status,@RequestParam(required=false) LocalDate from,@RequestParam(required=false) LocalDate to,@RequestParam(required=false) String code,@RequestParam(required=false) String phone,@RequestParam(defaultValue="0") int page,@AuthenticationPrincipal AppUserDetails user,Model model){var actor=SalesActor.from(user);try{model.addAttribute("result",queries.search(branchId,status,from,to,code,phone,page,actor));}catch(BusinessException error){model.addAttribute("error",error.getMessage());model.addAttribute("result",Page.empty());}model.addAttribute("branches",queries.branches(actor));model.addAttribute("branchId",branchId);model.addAttribute("status",status);model.addAttribute("from",from);model.addAttribute("to",to);model.addAttribute("code",code);model.addAttribute("phone",phone);return "orders/staff/list";}
    @GetMapping("/{id}") public String detail(@PathVariable Long id,@AuthenticationPrincipal AppUserDetails user,Model model){var screen=queries.detail(id,SalesActor.from(user));model.addAttribute("screen",screen);model.addAttribute("canCancel",rules.canCancel(screen.order().status(),screen.order().paymentStatus(),SalesActor.from(user).hasRole("STAFF")));return "orders/staff/detail";}
    public static class Action {
        private Long version;private OrderStatus target;private String reason;private BigDecimal cashReceived;
        private com.dienmay.sales.entity.PaymentMethod collectedMethod;private String paymentReference;
        private String shippingCarrier;private String trackingCode;
        public Long getVersion(){return version;}public void setVersion(Long v){version=v;}
        public OrderStatus getTarget(){return target;}public void setTarget(OrderStatus v){target=v;}
        public String getReason(){return reason;}public void setReason(String v){reason=v;}
        public BigDecimal getCashReceived(){return cashReceived;}public void setCashReceived(BigDecimal v){cashReceived=v;}
        public com.dienmay.sales.entity.PaymentMethod getCollectedMethod(){return collectedMethod;}public void setCollectedMethod(com.dienmay.sales.entity.PaymentMethod v){collectedMethod=v;}
        public String getPaymentReference(){return paymentReference;}public void setPaymentReference(String v){paymentReference=v;}
        public String getShippingCarrier(){return shippingCarrier;}public void setShippingCarrier(String v){shippingCarrier=v;}
        public String getTrackingCode(){return trackingCode;}public void setTrackingCode(String v){trackingCode=v;}
    }
    @PostMapping("/{id}/transition") public String change(@PathVariable Long id,@ModelAttribute Action action,BindingResult errors,@AuthenticationPrincipal AppUserDetails user,RedirectAttributes flash){
        if(errors.hasErrors())flash.addFlashAttribute("error","Thông tin thao tác hoặc số tiền không hợp lệ.");
        else if(action.target==OrderStatus.SHIPPING&&(action.shippingCarrier==null||action.shippingCarrier.isBlank()||action.trackingCode==null||action.trackingCode.isBlank()))
            flash.addFlashAttribute("error","Vui lòng chọn đơn vị vận chuyển và nhập mã vận đơn trước khi bàn giao.");
        else try{Long invoice=action.collectedMethod==null&&action.paymentReference==null&&action.shippingCarrier==null&&action.trackingCode==null
                ?service.change(id,action.version,action.target,action.reason,action.cashReceived,SalesActor.from(user))
                :service.change(id,action.version,action.target,action.reason,action.cashReceived,action.collectedMethod,action.paymentReference,action.shippingCarrier,action.trackingCode,SalesActor.from(user));
            flash.addFlashAttribute("success",invoice==null?"Đã cập nhật đơn hàng.":"Đã hoàn tất đơn và tạo hóa đơn.");}
        catch(BusinessException error){flash.addFlashAttribute("error",error.getMessage());}
        catch(OptimisticLockingFailureException error){flash.addFlashAttribute("error","Đơn đã được cập nhật, tải lại.");}
        return "redirect:/staff/orders/"+id;
    }
}
