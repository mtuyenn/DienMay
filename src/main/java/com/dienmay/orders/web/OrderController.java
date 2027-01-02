package com.dienmay.orders.web;
import com.dienmay.orders.dto.*;
import com.dienmay.orders.entity.DeliveryType;
import com.dienmay.orders.service.*;
import com.dienmay.orders.security.CustomerActor;
import com.dienmay.customer.auth.CustomerUserDetails;
import com.dienmay.customer.service.CustomerService;
import com.dienmay.storefront.cart.CartService;
import com.dienmay.storefront.web.CartController;
import com.dienmay.common.exception.BusinessException;
import com.dienmay.common.exception.ResourceNotFoundException;
import com.dienmay.marketing.dto.VoucherPreview;
import com.dienmay.marketing.service.VoucherService;
import jakarta.servlet.http.HttpSession;
import com.dienmay.orders.config.OrderProperties;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.validation.BindingResult;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.time.*;
import java.util.*;

@Controller public class OrderController {
    public static final String GUEST_ORDERS_KEY = "GUEST_ORDER_ACCESS";

    private final OrderPlacementService placement;
    private final GuestOrderPlacementService guestPlacement;
    private final OrderLifecycleService lifecycle;
    private final OrderQueryService queries;
    private final CheckoutPageService pages;
    private final CustomerService customers;
    private final CartService carts;
    private final Clock clock;
    private final VoucherService vouchers;
    private final OrderProperties orderProperties;
    private final VnpayPaymentService vnpay;
    private final org.springframework.beans.factory.ObjectProvider<StaffOrderService> staffOrderService;

    public OrderController(OrderPlacementService placement, OrderLifecycleService lifecycle, OrderQueryService queries,
                           CheckoutPageService pages, CustomerService customers, CartService carts, Clock clock,
                           GuestOrderPlacementService guestPlacement, VoucherService vouchers,
                           OrderProperties orderProperties, VnpayPaymentService vnpay,
                           org.springframework.beans.factory.ObjectProvider<StaffOrderService> staffOrderService) {
        this.vnpay = vnpay;
        this.placement = placement;
        this.guestPlacement = guestPlacement;
        this.lifecycle = lifecycle;
        this.queries = queries;
        this.pages = pages;
        this.customers = customers;
        this.carts = carts;
        this.clock = clock;
        this.vouchers = vouchers;
        this.orderProperties = orderProperties;
        this.staffOrderService = staffOrderService;
    }

    private CheckoutDrafts drafts(HttpSession session) {
        synchronized (org.springframework.web.util.WebUtils.getSessionMutex(session)) {
            CheckoutDrafts drafts = (CheckoutDrafts) session.getAttribute("CHECKOUT_DRAFTS");
            if (drafts == null) {
                drafts = new CheckoutDrafts();
                session.setAttribute("CHECKOUT_DRAFTS", drafts);
            }
            return drafts;
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Long> guestOrders(HttpSession session) {
        synchronized (org.springframework.web.util.WebUtils.getSessionMutex(session)) {
            Map<String, Long> map = (Map<String, Long>) session.getAttribute(GUEST_ORDERS_KEY);
            if (map == null) {
                map = new LinkedHashMap<>();
                session.setAttribute(GUEST_ORDERS_KEY, map);
            }
            return map;
        }
    }

    private void rememberGuestOrder(HttpSession session, String orderCode, Long customerId) {
        Map<String, Long> map = guestOrders(session);
        synchronized (map) {
            map.put(orderCode, customerId);
            while (map.size() > 20) {
                map.remove(map.keySet().iterator().next());
            }
        }
    }

    private Long resolveCheckoutOrderOwner(String orderCode, CustomerUserDetails user, HttpSession session) {
        if (user != null) {
            return user.getCustomerId();
        }
        throw new ResourceNotFoundException("Không tìm thấy đơn hàng.");
    }

    @GetMapping("/checkout")
    public String checkout(@RequestParam(required=false) String buyNow,@AuthenticationPrincipal CustomerUserDetails user,
                           HttpSession session, Model model,RedirectAttributes flash) {
        CheckoutForm form = new CheckoutForm();
        Long draftOwner = user.getCustomerId();
        com.dienmay.storefront.cart.CartState cart;
        try{cart=buyNow==null?CartController.state(session):CartController.buyNowSelection(session,buyNow);}
        catch(BusinessException error){flash.addFlashAttribute("error",error.getMessage());return "redirect:/cart";}
        var cartView = carts.view(cart);
        var draftItems = snapshotItems(cartView, cart);
        form.setPlaceToken(drafts(session).open(draftOwner, draftItems, snapshotUnitPrices(cartView),cart.colorSnapshot(),buyNow!=null));
        model.addAttribute("buyNow",buyNow!=null);
        form.setDeliveryType(DeliveryType.DELIVERY);
        form.setPaymentMethod(com.dienmay.orders.entity.OrderPaymentMethod.COD);
        var profile = customers.get(user.getCustomerId());
        if (profile != null) {
            form.setReceiverName(profile.fullName());
            form.setReceiverPhone(profile.phone());
            form.setDeliveryAddress(profile.address());
        }
        model.addAttribute("checkoutForm", form);
        checkoutModel(user, cartView, draftItems, model);
        return "storefront/checkout";
    }

    @PostMapping("/checkout")
    public String place(@ModelAttribute("checkoutForm") CheckoutForm form, BindingResult errors,
                        @AuthenticationPrincipal CustomerUserDetails user, HttpSession session,
                        Model model, RedirectAttributes flash) {
        Long draftOwner = user.getCustomerId();
        var checkoutDraft = drafts(session).get(form.getPlaceToken(),draftOwner);
        if (!errors.hasErrors()) try {
            if (form.getDeliveryType() == DeliveryType.PICKUP
                    || form.getPaymentMethod() == com.dienmay.orders.entity.OrderPaymentMethod.PAY_AT_STORE) {
                throw new BusinessException("Cửa hàng chỉ bán trực tuyến và hỗ trợ giao hàng tận nơi (COD hoặc thanh toán trực tuyến).");
            }
            form.setDeliveryType(DeliveryType.DELIVERY);
            var draft = drafts(session).get(form.getPlaceToken(), draftOwner);
            if (draft == null) throw new BusinessException("Trang đặt hàng đã cũ. Vui lòng mở lại từ giỏ.");
            form.setDeliveryAddress(com.dienmay.common.address.VietnamAddressBook.resolve(form,form.getDeliveryAddress(),true));

            // Hệ thống tự động chọn kho chi nhánh gần địa chỉ khách nhất còn đủ hàng
            Long resolvedBranchId = pages.chooseNearestEligibleBranch(draft.items(), form.getDeliveryAddress());
            if (resolvedBranchId == null) {
                resolvedBranchId = form.getBranchId();
            }

            var lines = draft.items().entrySet().stream().map(e -> new OrderLineRequest(e.getKey(), e.getValue())).toList();
            String finalNote = appendSelectedColors(form.getNote(), draft.items().keySet(), draft.colors());
            var request = new PlaceOrderRequest(form.getPlaceToken(), resolvedBranchId, DeliveryType.DELIVERY, form.getPaymentMethod(),
                    form.getReceiverName(), form.getReceiverPhone(), form.getDeliveryAddress(), finalNote, lines, form.getVoucherCode(), draft.unitPrices());
            OrderView result = placement.place(request, new CustomerActor(draftOwner));

            // Retry token cũ không được xóa giỏ MỚI khách đã thêm sau lần đặt trước.
            var cart = CartController.state(session);
            synchronized (cart) {
                if (!draft.buyNow() && cart.snapshot().equals(draft.items())) carts.clear(cart);
            }
            flash.addFlashAttribute("success", "Đặt hàng thành công.");
            return "redirect:/orders/" + result.code();
        } catch (com.dienmay.orders.exception.OrderPriceChangedException error) {
            errors.reject("priceChanged", error.getMessage());
            model.addAttribute("priceChangedNotice", true);
        } catch (BusinessException error) {
            errors.reject("placement", error.getMessage());
        }
        // Luôn dựng lại 1 bản chụp giỏ + giá duy nhất và gắn token mới khớp hoàn toàn với màn hình hiển thị lại.
        boolean direct = checkoutDraft!=null&&checkoutDraft.buyNow();
        var cart = direct?com.dienmay.storefront.cart.CartState.fromSnapshot(checkoutDraft.items(),checkoutDraft.colors()):CartController.state(session);
        var refreshedCart = carts.view(cart);
        var refreshedItems = snapshotItems(refreshedCart, cart);
        form.setDeliveryType(DeliveryType.DELIVERY);
        form.setPlaceToken(drafts(session).open(draftOwner, refreshedItems, snapshotUnitPrices(refreshedCart),cart.colorSnapshot(),direct));
        model.addAttribute("buyNow",direct);
        checkoutModel(user, refreshedCart, refreshedItems, model);
        return "storefront/checkout";
    }

    private static String appendSelectedColors(String rawNote, Set<Long> productIds, Map<Long, String> colorMap) {
        if (colorMap == null || colorMap.isEmpty()) return rawNote;
        var chosen = new ArrayList<String>();
        for (Long pid : productIds) {
            String c = colorMap.get(pid);
            if (c != null && !c.isBlank()) chosen.add("#" + pid + ": " + c.strip());
        }
        if (chosen.isEmpty()) return rawNote;
        String suffix = "Màu chọn (" + String.join(", ", chosen) + ")";
        String base = rawNote == null ? "" : rawNote.strip();
        String merged = base.isEmpty() ? suffix : base + " | " + suffix;
        return merged.length() <= 500 ? merged : merged.substring(0, 500);
    }

    private void checkoutModel(CustomerUserDetails user, com.dienmay.storefront.dto.CartView cartView,
                               Map<Long, Integer> items, Model model) {
        model.addAttribute("fullName", user.getFullName());
        model.addAttribute("isGuest", false);
        model.addAttribute("cart", cartView);
        model.addAttribute("branches", pages.branches(items));
        model.addAttribute("ownedVouchers",vouchers.wallet(user.getCustomerId(),cartView.total()));
        addPaymentOptions(model);
    }

    private void addPaymentOptions(Model model) {
        boolean sandbox = orderProperties.isVnpaySandboxMode();
        boolean online = orderProperties.isOnlineCheckoutAvailable();
        model.addAttribute("onlinePaymentEnabled", online);
        model.addAttribute("vnpaySandboxMode", sandbox);
    }

    private Map<Long, Integer> snapshotItems(com.dienmay.storefront.dto.CartView cartView,
                                             com.dienmay.storefront.cart.CartState cartState) {
        Map<Long, Integer> map = new LinkedHashMap<>();
        if (cartView != null && cartView.lines() != null && !cartView.lines().isEmpty()) {
            for (var line : cartView.lines()) {
                if (line.productId() != null && line.quantity() > 0) {
                    map.put(line.productId(), line.quantity());
                }
            }
            return map;
        }
        return cartState != null ? cartState.snapshot() : map;
    }

    private Map<Long, java.math.BigDecimal> snapshotUnitPrices(com.dienmay.storefront.dto.CartView cartView) {
        Map<Long, java.math.BigDecimal> map = new HashMap<>();
        if (cartView != null && cartView.lines() != null) {
            for (var line : cartView.lines()) {
                if (line.productId() != null && line.price() != null) {
                    map.put(line.productId(), line.price());
                }
            }
        }
        return map;
    }

    @GetMapping("/checkout/voucher-preview")
    @ResponseBody
    public VoucherPreview previewVoucher(@RequestParam(name = "code", required = false) String code,
                                        @RequestParam(required=false) String placeToken,
                                        @AuthenticationPrincipal CustomerUserDetails user,HttpSession session) {
        var draft=placeToken==null?null:drafts(session).get(placeToken,user.getCustomerId());
        if(placeToken!=null&&draft==null)throw new ResourceNotFoundException("Trang đặt hàng đã hết hạn. Vui lòng mở lại.");
        var state=draft==null?CartController.state(session):com.dienmay.storefront.cart.CartState.fromSnapshot(draft.items(),draft.colors());
        var cartView = carts.view(state);
        return vouchers.preview(code, cartView.total(),user.getCustomerId());
    }

    @GetMapping({"/account/orders", "/orders"})
    public String list(@AuthenticationPrincipal CustomerUserDetails user,
                       @RequestParam(required = false) com.dienmay.orders.entity.OrderStatus status,
                       @RequestParam(defaultValue = "0") int page, Model model) {
        var result = queries.customerPage(new CustomerActor(user.getCustomerId()), status, page);
        model.addAttribute("orders", result.getContent());
        model.addAttribute("result", result);
        model.addAttribute("status", status);
        return "storefront/orders/list";
    }

    @GetMapping("/orders/{code}")
    public String detail(@PathVariable String code, @AuthenticationPrincipal CustomerUserDetails user, Model model) {
        orderModel(code, user.getCustomerId(), false, model);
        return "storefront/orders/detail";
    }

    @GetMapping("/checkout/orders/{code}")
    public String guestDetail(@PathVariable String code, @AuthenticationPrincipal CustomerUserDetails user,
                              HttpSession session, Model model) {
        Long ownerId = resolveCheckoutOrderOwner(code, user, session);
        orderModel(code, ownerId, user == null, model);
        return "storefront/orders/detail";
    }

    @GetMapping("/checkout/pay/{orderCode}")
    public String payment(@PathVariable String orderCode, @AuthenticationPrincipal CustomerUserDetails user,
                          HttpSession session, Model model) {
        Long ownerId = resolveCheckoutOrderOwner(orderCode, user, session);
        orderModel(orderCode, ownerId, user == null, model);
        return "storefront/orders/pay";
    }

    @PostMapping("/checkout/pay/{orderCode}")
    public String pay(@PathVariable String orderCode, @AuthenticationPrincipal CustomerUserDetails user,
                      HttpSession session, RedirectAttributes flash) {
        Long ownerId = resolveCheckoutOrderOwner(orderCode, user, session);
        try {
            lifecycle.pay(orderCode, new CustomerActor(ownerId));
            flash.addFlashAttribute("success", "Thanh toán thành công.");
        } catch (BusinessException error) {
            flash.addFlashAttribute("error", error.getMessage());
        }
        return user == null ? "redirect:/checkout/orders/" + orderCode : "redirect:/orders/" + orderCode;
    }

    @PostMapping("/checkout/pay/{orderCode}/vnpay")
    public String startVnpay(@PathVariable String orderCode, @AuthenticationPrincipal CustomerUserDetails user,
                             HttpSession session, jakarta.servlet.http.HttpServletRequest request,
                             RedirectAttributes flash) {
        Long ownerId = resolveCheckoutOrderOwner(orderCode, user, session);
        try {
            var init = vnpay.initiateAttempt(orderCode, new CustomerActor(ownerId), request.getRemoteAddr());
            return "redirect:" + init.redirectUrl();
        } catch (BusinessException error) {
            flash.addFlashAttribute("error", error.getMessage());
            return "redirect:/checkout/pay/" + orderCode;
        }
    }

    @GetMapping("/checkout/pay/vnpay/return")
    public String vnpayReturn(@RequestParam Map<String, String> params,
                              @AuthenticationPrincipal CustomerUserDetails user,
                              HttpSession session, Model model) {
        Map<String, Long> guestAccess = Map.of();
        if (user == null) {
            var guestOrderMap = guestOrders(session);
            synchronized (guestOrderMap) {
                guestAccess = Map.copyOf(guestOrderMap);
            }
        }
        var actor = user == null ? null : new CustomerActor(user.getCustomerId());
        model.addAttribute("result", vnpay.inspectReturn(params, actor, guestAccess));
        model.addAttribute("guestOrder", user == null);
        return "storefront/orders/vnpay-return";
    }

    @PostMapping("/orders/{code}/cancel")
    public String cancel(@PathVariable String code, @RequestParam(required = false) String reason,
                         @AuthenticationPrincipal CustomerUserDetails user, RedirectAttributes flash) {
        try {
            var actor = new CustomerActor(user.getCustomerId());
            var cancelled = lifecycle.cancel(code, reason, actor);
            flash.addFlashAttribute("success", buildCancelMessage(cancelled));
        } catch (BusinessException error) {
            flash.addFlashAttribute("error", error.getMessage());
        }
        return "redirect:/orders/" + code;
    }

    @PostMapping("/orders/{code}/confirm-received")
    public String confirmReceived(@PathVariable String code, @AuthenticationPrincipal CustomerUserDetails user,
                                  RedirectAttributes flash) {
        try {
            staffOrderService.getObject().confirmReceivedByCustomer(code, new CustomerActor(user.getCustomerId()));
            flash.addFlashAttribute("success", "Cảm ơn bạn đã xác nhận nhận hàng! Hóa đơn và bảo hành điện tử đã được kích hoạt.");
        } catch (BusinessException error) {
            flash.addFlashAttribute("error", error.getMessage());
        }
        return "redirect:/orders/" + code;
    }

    @PostMapping("/checkout/orders/{code}/cancel")
    public String guestCancel(@PathVariable String code, @RequestParam(required = false) String reason,
                              @AuthenticationPrincipal CustomerUserDetails user, HttpSession session,
                              RedirectAttributes flash) {
        Long ownerId = resolveCheckoutOrderOwner(code, user, session);
        try {
            var actor = new CustomerActor(ownerId);
            var cancelled = lifecycle.cancel(code, reason, actor);
            flash.addFlashAttribute("success", buildCancelMessage(cancelled));
        } catch (BusinessException error) {
            flash.addFlashAttribute("error", error.getMessage());
        }
        return user == null ? "redirect:/checkout/orders/" + code : "redirect:/orders/" + code;
    }

    private String buildCancelMessage(OrderView order) {
        if (order != null && "PAID".equals(order.paymentStatus())) {
            return "Đã hủy đơn và nhả hàng. Bản demo không gửi yêu cầu hoàn tiền đến VNPAY.";
        }
        return "Đã hủy đơn và nhả hàng.";
    }

    private void orderModel(String code, Long customerId, boolean guestOrder, Model model) {
        var order = queries.get(code, new CustomerActor(customerId));
        model.addAttribute("order", order);
        model.addAttribute("guestOrder", guestOrder);
        addPaymentOptions(model);
        model.addAttribute("expiresMillis", order.expiresAt() == null ? null : order.expiresAt().atZone(clock.getZone()).toInstant().toEpochMilli());
    }
}
