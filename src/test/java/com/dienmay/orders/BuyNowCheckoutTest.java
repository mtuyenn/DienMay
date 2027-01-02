package com.dienmay.orders;

import com.dienmay.common.exception.BusinessException;
import com.dienmay.config.SecurityConfig;
import com.dienmay.customer.auth.CustomerUserDetails;
import com.dienmay.customer.entity.Customer;
import com.dienmay.customer.service.CustomerService;
import com.dienmay.orders.config.OrderProperties;
import com.dienmay.orders.dto.*;
import com.dienmay.orders.security.CustomerActor;
import com.dienmay.orders.service.*;
import com.dienmay.orders.web.*;
import com.dienmay.storefront.cart.*;
import com.dienmay.storefront.dto.*;
import com.dienmay.storefront.web.CartController;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import java.math.BigDecimal;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({OrderController.class,CartController.class})
@Import({SecurityConfig.class,CheckoutReviewTest.Time.class})
class BuyNowCheckoutTest extends com.dienmay.support.ActiveEmployeeWebFixture {
    @Autowired MockMvc mvc;
    @MockitoBean com.dienmay.marketing.service.VoucherService vouchers;
    @MockitoBean VnpayPaymentService vnpay;
    @MockitoBean GuestOrderPlacementService guestPlacement;
    @MockitoBean OrderPlacementService placement;
    @MockitoBean OrderLifecycleService lifecycle;
    @MockitoBean OrderQueryService queries;
    @MockitoBean CheckoutPageService pages;
    @MockitoBean CustomerService customers;
    @MockitoBean CartService carts;
    @MockitoBean OrderProperties properties;
    MockHttpSession session;

    @BeforeEach void setup(){
        session=new MockHttpSession();login();
        when(carts.view(any())).thenAnswer(call->{
            CartState state=call.getArgument(0);
            var lines=state.snapshot().entrySet().stream().map(e->new CartLine(e.getKey(),"Sản phẩm "+e.getKey(),null,e.getValue(),
                    new BigDecimal("250000"),new BigDecimal("250000").multiply(BigDecimal.valueOf(e.getValue())),null)).toList();
            return new CartView(lines,lines.stream().map(CartLine::lineTotal).reduce(BigDecimal.ZERO,BigDecimal::add),!lines.isEmpty());
        });
        doAnswer(call->{
            CartState state=call.getArgument(0);Long id=call.getArgument(1);int qty=call.getArgument(2);String color=call.getArgument(3);
            if(qty<1||qty>20)throw new BusinessException("Số lượng không hợp lệ.");
            ReflectionTestUtils.invokeMethod(state,"put",id,qty);
            if(color!=null)ReflectionTestUtils.invokeMethod(state,"putColor",id,color);
            return null;
        }).when(carts).add(any(),anyLong(),anyInt(),nullable(String.class));
        when(pages.chooseNearestEligibleBranch(any(),any())).thenReturn(1L);
    }
    private void login(){
        Customer c=new Customer();ReflectionTestUtils.setField(c,"id",1L);c.setEmail("points@example.test");c.setPasswordHash("hash");c.setFullName("Khách thử");
        var user=new CustomerUserDetails(c);
        session.setAttribute(SecurityConfig.CUSTOMER_CONTEXT,new SecurityContextImpl(UsernamePasswordAuthenticationToken.authenticated(user,null,user.getAuthorities())));
    }
    @Test void buyNowCheckoutListsOwnedVoucherWithItsConditions()throws Exception{
        var owned=new com.dienmay.loyalty.service.OwnedVoucherService.Owned(5,"LP-CHECKOUT",1,10,new BigDecimal("1000000"),new BigDecimal("100000"),java.time.LocalDateTime.now().plusDays(30),null,"AVAILABLE",true);
        when(vouchers.wallet(eq(1L),any())).thenReturn(List.of(owned));
        mvc.perform(get(start(7,5,"Xanh")).session(session)).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("LP-CHECKOUT")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("1.000.000")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data-voucher-pick")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("checkout-vouchers.js")));
    }
    private String start(long id,int quantity,String color)throws Exception{
        return mvc.perform(post("/cart/buy-now").session(session).with(csrf()).param("productId",String.valueOf(id))
                .param("quantity",String.valueOf(quantity)).param("color",color)).andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
    }
    private String token(String url)throws Exception{
        var response=mvc.perform(get(url).session(session)).andExpect(status().isOk()).andExpect(model().attribute("buyNow",true)).andReturn();
        return ((CheckoutForm)response.getModelAndView().getModel().get("checkoutForm")).getPlaceToken();
    }
    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder place(String token){
        return post("/checkout").session(session).with(csrf()).param("placeToken",token).param("deliveryType","DELIVERY").param("paymentMethod","COD")
                .param("receiverName","Khách thử").param("receiverPhone","0912345678").param("deliveryAddress","123 Cầu Giấy, Hà Nội");
    }

    @Test void buyNow_completionKeepsEvenAnIdenticalExistingCartAndUsesSelectedColor()throws Exception{
        var cart=CartController.state(session);ReflectionTestUtils.invokeMethod(cart,"put",7L,1);ReflectionTestUtils.invokeMethod(cart,"putColor",7L,"Đỏ");
        String token=token(start(7,1,"Xanh"));
        var result=mock(OrderView.class);when(result.code()).thenReturn("BUY-NOW");when(placement.place(any(),any())).thenReturn(result);
        mvc.perform(place(token)).andExpect(redirectedUrl("/orders/BUY-NOW"));
        assertThat(cart.snapshot()).containsExactly(Map.entry(7L,1));assertThat(cart.colorSnapshot()).containsEntry(7L,"Đỏ");
        verify(carts,never()).clear(any());
        var capture=ArgumentCaptor.forClass(PlaceOrderRequest.class);verify(placement).place(capture.capture(),eq(new CustomerActor(1L)));
        assertThat(capture.getValue().items()).containsExactly(new OrderLineRequest(7L,1));assertThat(capture.getValue().note()).contains("Xanh").doesNotContain("Đỏ");
    }

    @Test void buyNow_validationErrorRepricesOnlyDirectSelectionAndKeepsItsMode()throws Exception{
        var cart=CartController.state(session);ReflectionTestUtils.invokeMethod(cart,"put",9L,3);
        String token=token(start(7,2,"Bạc"));when(placement.place(any(),any())).thenThrow(new BusinessException("Voucher không hợp lệ."));
        var failed=mvc.perform(place(token)).andExpect(status().isOk()).andExpect(model().attribute("buyNow",true)).andExpect(model().attributeHasErrors("checkoutForm")).andReturn();
        var model=failed.getModelAndView().getModel();
        assertThat(((CartView)model.get("cart")).lines()).singleElement().satisfies(line->{assertThat(line.productId()).isEqualTo(7);assertThat(line.quantity()).isEqualTo(2);});
        var refreshed=((CheckoutDrafts)session.getAttribute("CHECKOUT_DRAFTS")).get(((CheckoutForm)model.get("checkoutForm")).getPlaceToken(),1L);
        assertThat(refreshed.buyNow()).isTrue();assertThat(refreshed.colors()).containsEntry(7L,"Bạc");assertThat(cart.snapshot()).containsExactly(Map.entry(9L,3));
    }

    @Test void buyNow_anonymousSelectionSurvivesLoginAndDoesNotEnterCart()throws Exception{
        session.removeAttribute(SecurityConfig.CUSTOMER_CONTEXT);
        String url=start(7,2,"Trắng");mvc.perform(get(url).session(session)).andExpect(redirectedUrl("http://localhost/customer/login"));
        assertThat(CartController.state(session).snapshot()).isEmpty();login();
        String token=token(url);var draft=((CheckoutDrafts)session.getAttribute("CHECKOUT_DRAFTS")).get(token,1L);
        assertThat(draft.items()).containsExactly(Map.entry(7L,2));assertThat(draft.colors()).containsEntry(7L,"Trắng");
    }

    @Test void buyNow_twoTabsRemainSeparateAndVoucherUsesItsCheckoutTotal()throws Exception{
        var cart=CartController.state(session);ReflectionTestUtils.invokeMethod(cart,"put",9L,20);
        String first=start(7,1,"Đen"),second=start(8,2,"Trắng");
        String firstToken=token(first),secondToken=token(second);
        var drafts=(CheckoutDrafts)session.getAttribute("CHECKOUT_DRAFTS");
        assertThat(drafts.get(firstToken,1L).items()).containsExactly(Map.entry(7L,1));assertThat(drafts.get(secondToken,1L).items()).containsExactly(Map.entry(8L,2));
        mvc.perform(get("/checkout/voucher-preview").session(session).param("code","DEMO").param("placeToken",firstToken)).andExpect(status().isOk());
        verify(vouchers).preview(eq("DEMO"),eq(new BigDecimal("250000")),anyLong());
        assertThat(cart.snapshot()).containsExactly(Map.entry(9L,20));
    }

    @Test void buyNow_rejectsInvalidQuantityAndRequiresCsrf()throws Exception{
        mvc.perform(post("/cart/buy-now").session(session).with(csrf()).param("productId","7").param("quantity","0"))
                .andExpect(redirectedUrl("/products/7")).andExpect(flash().attributeExists("error"));
        mvc.perform(post("/cart/buy-now").session(session).param("productId","7")).andExpect(status().isForbidden());
        assertThat(CartController.state(session).snapshot()).isEmpty();
    }
    @Test void expiredSelectionRedirectsWithAnExplanationInsteadOfOpeningTheCartCheckout()throws Exception{
        mvc.perform(get("/checkout").session(session).param("buyNow",UUID.randomUUID().toString()))
                .andExpect(redirectedUrl("/cart")).andExpect(flash().attributeExists("error"));
        mvc.perform(get("/checkout/voucher-preview").session(session).param("placeToken",UUID.randomUUID().toString())).andExpect(status().isNotFound());
    }
}
