package com.dienmay.orders;

import com.dienmay.common.exception.BusinessException;
import com.dienmay.config.SecurityConfig;
import com.dienmay.customer.auth.CustomerUserDetails;
import com.dienmay.customer.entity.Customer;
import com.dienmay.customer.service.CustomerService;
import com.dienmay.orders.config.OrderProperties;
import com.dienmay.orders.dto.CheckoutForm;
import com.dienmay.orders.dto.OrderView;
import com.dienmay.orders.dto.PlaceOrderRequest;
import com.dienmay.orders.entity.DeliveryType;
import com.dienmay.orders.entity.OrderPaymentMethod;
import com.dienmay.orders.entity.OrderStatus;
import com.dienmay.orders.exception.OrderPriceChangedException;
import com.dienmay.orders.security.CustomerActor;
import com.dienmay.orders.service.*;
import com.dienmay.orders.web.CheckoutDrafts;
import com.dienmay.orders.web.OrderController;
import com.dienmay.storefront.cart.CartService;
import com.dienmay.storefront.dto.CartLine;
import com.dienmay.storefront.dto.CartView;
import com.dienmay.storefront.web.CartController;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(OrderController.class)
@Import({SecurityConfig.class, CheckoutReviewTest.Time.class})
class CheckoutReviewTest extends com.dienmay.support.ActiveEmployeeWebFixture {
    @TestConfiguration static class Time { @Bean Clock clock() { return Clock.system(ZoneId.of("Asia/Ho_Chi_Minh")); } }

    @Autowired MockMvc mvc;
    @MockitoBean com.dienmay.marketing.service.VoucherService vouchers;
    @MockitoBean com.dienmay.orders.service.VnpayPaymentService vnpay;
    @MockitoBean GuestOrderPlacementService guestPlacement;
    @MockitoBean OrderPlacementService placement;
    @MockitoBean OrderLifecycleService lifecycle;
    @MockitoBean OrderQueryService queries;
    @MockitoBean CheckoutPageService pages;
    @MockitoBean CustomerService customers;
    @MockitoBean CartService carts;
    @MockitoBean OrderProperties properties;

    MockHttpSession session;

    @BeforeEach
    void setup() {
        Customer c = new Customer();
        ReflectionTestUtils.setField(c, "id", 1L);
        c.setEmail("a@example.test");
        c.setPasswordHash("hash");
        c.setFullName("Khách A");
        var principal = new CustomerUserDetails(c);
        session = new MockHttpSession();
        session.setAttribute(SecurityConfig.CUSTOMER_CONTEXT,
                new SecurityContextImpl(UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities())));
        when(carts.view(any())).thenReturn(new CartView(List.of(), BigDecimal.ZERO, false));
        when(properties.isOnlineCheckoutAvailable()).thenReturn(true);
    }

    private CartView cartOf(int qty, String unitPrice) {
        var p = new BigDecimal(unitPrice);
        var lineTotal = p.multiply(BigDecimal.valueOf(qty));
        return new CartView(List.of(new CartLine(7L, "Tivi", null, qty, p, lineTotal, null)), lineTotal, true);
    }

    @Test
    void checkout_simulatedOnlineDisabled_omitsOnlineCardAndOption() throws Exception {
        when(properties.isOnlineCheckoutAvailable()).thenReturn(false);
        var result = mvc.perform(get("/checkout").session(session))
                .andExpect(status().isOk())
                .andExpect(model().attribute("onlinePaymentEnabled", false))
                .andReturn();
        String html = result.getResponse().getContentAsString();
        assertThat(html.contains("data-payment-card=\"ONLINE\"")).isFalse();
        assertThat(html.contains("<option value=\"ONLINE\"")).isFalse();
        assertThat(html.contains("data-payment-card=\"PAY_AT_STORE\"")).isFalse();
        assertThat(html).contains("data-payment-card=\"COD\"");
    }

    @Test
    void orderDetail_simulatedOnlineDisabled_hidesSimulatedPayButtonButKeepsViewAndCancel() throws Exception {
        when(properties.isOnlineCheckoutAvailable()).thenReturn(false);
        var order = new OrderView(
                10L, "DH-PEND", OrderStatus.PENDING_PAYMENT, "CN Hà Nội", DeliveryType.DELIVERY,
                OrderPaymentMethod.ONLINE, "Khách A", "0912345678", "123 HN", null,
                null, new BigDecimal("10000000.00"), BigDecimal.ZERO, new BigDecimal("10000000.00"),
                LocalDateTime.now().plusMinutes(15), LocalDateTime.now(), null, null,
                BigDecimal.ZERO, List.of(), List.of());
        when(queries.get("DH-PEND", new CustomerActor(1L))).thenReturn(order);

        mvc.perform(get("/orders/DH-PEND").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("/checkout/pay/DH-PEND"))))
                .andExpect(content().string(containsString("/orders/DH-PEND/cancel")));
    }

    @Test
    void orderProperties_prodProfileActive_alwaysDisablesSimulatedOnlinePayment() {
        MockEnvironment prodEnv = new MockEnvironment().withProperty("app.order.simulated-online-payment-enabled", "true");
        prodEnv.setActiveProfiles("prod");
        OrderProperties prodProps = new OrderProperties(prodEnv);
        prodProps.setSimulatedOnlinePaymentEnabled(true);
        assertThat(prodProps.isSimulatedOnlinePaymentEnabled()).isFalse();

        MockEnvironment devEnv = new MockEnvironment();
        devEnv.setActiveProfiles("dev");
        OrderProperties devProps = new OrderProperties(devEnv);
        assertThat(devProps.isSimulatedOnlinePaymentEnabled()).isTrue();
    }

    @Test
    void checkout_singleCartRead_savesExactlyDisplayedPriceInDraft() throws Exception {
        var state = CartController.state(session);
        ReflectionTestUtils.invokeMethod(state, "put", 7L, 1);
        when(carts.view(any())).thenReturn(cartOf(1, "10000000"), cartOf(1, "8000000"));

        var result = mvc.perform(get("/checkout").session(session)).andExpect(status().isOk()).andReturn();
        var model = result.getModelAndView().getModel();
        var token = ((CheckoutForm) model.get("checkoutForm")).getPlaceToken();
        var draft = ((CheckoutDrafts) session.getAttribute("CHECKOUT_DRAFTS")).get(token, 1L);
        BigDecimal shown = ((CartView) model.get("cart")).lines().getFirst().price();

        assertThat(draft.unitPrices().get(7L)).isEqualByComparingTo(shown);
        verify(carts, times(1)).view(any());
    }

    @Test
    void checkout_twoTabsAndRetryAfterError_matchesDisplayedCartAndSubmitsUpdatedQtyForMember() throws Exception {
        // 1. Member flow: open with qty=1, tab 2 changes cart to qty=2, submit fails voucher -> retry token matches qty=2 and succeeds
        var state = CartController.state(session);
        ReflectionTestUtils.invokeMethod(state, "put", 7L, 1);
        when(carts.view(any())).thenReturn(cartOf(1, "10000000"));
        when(pages.chooseNearestEligibleBranch(any(), any())).thenReturn(1L);
        var opened = mvc.perform(get("/checkout").session(session)).andExpect(status().isOk()).andReturn();
        var firstToken = ((CheckoutForm) opened.getModelAndView().getModel().get("checkoutForm")).getPlaceToken();

        ReflectionTestUtils.invokeMethod(state, "put", 7L, 2);
        when(carts.view(any())).thenReturn(cartOf(2, "10000000"));
        when(placement.place(any(), eq(new CustomerActor(1L)))).thenThrow(new BusinessException("Mã giảm giá đã hết hạn."));

        var failed = mvc.perform(post("/checkout").session(session).with(csrf())
                        .param("placeToken", firstToken)
                        .param("deliveryType", "DELIVERY").param("paymentMethod", "COD")
                        .param("receiverName", "Khách A").param("receiverPhone", "0912345678")
                        .param("deliveryAddress", "123 Cầu Giấy, Hà Nội"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasErrors("checkoutForm"))
                .andReturn();
        var failedModel = failed.getModelAndView().getModel();
        String retryToken = ((CheckoutForm) failedModel.get("checkoutForm")).getPlaceToken();
        var retryDraft = ((CheckoutDrafts) session.getAttribute("CHECKOUT_DRAFTS")).get(retryToken, 1L);
        int shownQty = ((CartView) failedModel.get("cart")).lines().getFirst().quantity();
        assertThat(retryDraft.items().get(7L)).isEqualTo(shownQty).isEqualTo(2);

        // Actual retry submits the returned token and records qty=2
        var createdOrder = new OrderView(
                99L, "DH-RETRY-M", OrderStatus.PLACED, "CN HN", DeliveryType.DELIVERY,
                OrderPaymentMethod.COD, "Khách A", "0912345678", "123 Cầu Giấy, Hà Nội", null,
                new BigDecimal("20000000"), new BigDecimal("20000000"), null, LocalDateTime.now(),
                null, null, BigDecimal.ZERO, List.of(), List.of());
        reset(placement);
        when(placement.place(any(), eq(new CustomerActor(1L)))).thenReturn(createdOrder);
        mvc.perform(post("/checkout").session(session).with(csrf())
                        .param("placeToken", retryToken)
                        .param("deliveryType", "DELIVERY").param("paymentMethod", "COD")
                        .param("receiverName", "Khách A").param("receiverPhone", "0912345678")
                        .param("deliveryAddress", "123 Cầu Giấy, Hà Nội"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/orders/DH-RETRY-M"));
        var captor = ArgumentCaptor.forClass(PlaceOrderRequest.class);
        verify(placement).place(captor.capture(), eq(new CustomerActor(1L)));
        assertThat(captor.getValue().items()).singleElement().satisfies(line -> {
            assertThat(line.productId()).isEqualTo(7L);
            assertThat(line.quantity()).isEqualTo(2);
        });

        // 2. Price increased throws OrderPriceChangedException -> refreshed token carries new price 10M
        ReflectionTestUtils.invokeMethod(state, "put", 7L, 1);
        when(carts.view(any())).thenReturn(cartOf(1, "8000000"));
        var memberOpen = mvc.perform(get("/checkout").session(session)).andExpect(status().isOk()).andReturn();
        var memberToken = ((CheckoutForm) memberOpen.getModelAndView().getModel().get("checkoutForm")).getPlaceToken();

        reset(placement);
        when(placement.place(any(), eq(new CustomerActor(1L))))
                .thenThrow(new OrderPriceChangedException("Giá ưu đãi vừa tăng lên 10000000 đ."));
        when(carts.view(any())).thenReturn(cartOf(1, "10000000"));
        var priceErr = mvc.perform(post("/checkout").session(session).with(csrf())
                        .param("placeToken", memberToken)
                        .param("deliveryType", "DELIVERY").param("paymentMethod", "COD")
                        .param("receiverName", "Khách A").param("receiverPhone", "0912345678")
                        .param("deliveryAddress", "123 Cầu Giấy, Hà Nội"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("priceChangedNotice", true))
                .andReturn();
        String newMemberToken = ((CheckoutForm) priceErr.getModelAndView().getModel().get("checkoutForm")).getPlaceToken();
        var refreshedDraft = ((CheckoutDrafts) session.getAttribute("CHECKOUT_DRAFTS")).get(newMemberToken, 1L);
        assertThat(refreshedDraft.unitPrices().get(7L)).isEqualByComparingTo("10000000");
    }
}
