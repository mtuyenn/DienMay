package com.dienmay.storefront.web;
import com.dienmay.storefront.cart.*;
import com.dienmay.common.exception.BusinessException;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.WebUtils;
@Controller public class CartController {
    public static final String CART_KEY="STOREFRONT_CART";
    private static final String BUY_NOW_KEY="BUY_NOW_SELECTIONS";
    private final CartService service;
    public CartController(CartService service){this.service=service;}
    public static CartState state(HttpSession session){synchronized(WebUtils.getSessionMutex(session)){CartState cart=(CartState)session.getAttribute(CART_KEY);if(cart==null){cart=new CartState();session.setAttribute(CART_KEY,cart);}return cart;}}
    @GetMapping("/cart") public String cart(HttpSession session,Model model){var st=state(session);model.addAttribute("cart",service.view(st));model.addAttribute("cartColors",st.colorSnapshot());return "storefront/cart";}
    @PostMapping("/cart/items") public String add(@RequestParam Long productId,@RequestParam(defaultValue="1") int quantity,@RequestParam(required=false) String color,HttpSession session,RedirectAttributes flash){return mutate(()->{if(color==null||color.isBlank())service.add(state(session),productId,quantity);else service.add(state(session),productId,quantity,color);},flash);}
    @PostMapping("/cart/buy-now")
    public String buyNow(@RequestParam Long productId,@RequestParam(defaultValue="1") int quantity,
                         @RequestParam(required=false) String color,HttpSession session,RedirectAttributes flash){
        try{
            CartState selection=new CartState();
            service.add(selection,productId,quantity,color);
            String token=java.util.UUID.randomUUID().toString();
            synchronized(WebUtils.getSessionMutex(session)){
                var selections=selections(session);
                selections.put(token,selection);
                while(selections.size()>10)selections.remove(selections.keySet().iterator().next());
            }
            // GET checkout được lưu qua bước đăng nhập; không đụng đến giỏ đang có.
            return "redirect:/checkout?buyNow="+token;
        }catch(BusinessException error){flash.addFlashAttribute("error",error.getMessage());return "redirect:/products/"+productId;}
    }
    @SuppressWarnings("unchecked")
    private static java.util.LinkedHashMap<String,CartState> selections(HttpSession session){
        var selections=(java.util.LinkedHashMap<String,CartState>)session.getAttribute(BUY_NOW_KEY);
        if(selections==null){selections=new java.util.LinkedHashMap<>();session.setAttribute(BUY_NOW_KEY,selections);}
        return selections;
    }
    public static CartState buyNowSelection(HttpSession session,String token){
        synchronized(WebUtils.getSessionMutex(session)){
            CartState selection=selections(session).get(token);
            if(selection==null)throw new BusinessException("Lượt mua ngay đã hết hạn. Vui lòng chọn lại sản phẩm.");
            return selection;
        }
    }
    @PostMapping("/cart/items/{id}") public String change(@PathVariable Long id,@RequestParam int quantity,HttpSession session,RedirectAttributes flash){return mutate(()->service.change(state(session),id,quantity),flash);}
    @PostMapping("/cart/items/{id}/remove") public String remove(@PathVariable Long id,HttpSession session,RedirectAttributes flash){return mutate(()->service.remove(state(session),id),flash);}
    @PostMapping("/cart/clear") public String clear(HttpSession session,RedirectAttributes flash){return mutate(()->service.clear(state(session)),flash);}
    private String mutate(Runnable action,RedirectAttributes flash){try{action.run();flash.addFlashAttribute("success","Đã cập nhật giỏ hàng.");}catch(BusinessException error){flash.addFlashAttribute("error",error.getMessage());}return "redirect:/cart";}
}
