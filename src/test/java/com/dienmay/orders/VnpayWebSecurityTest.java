package com.dienmay.orders;

import com.dienmay.config.SecurityConfig;
import com.dienmay.customer.auth.CustomerUserDetails;
import com.dienmay.customer.entity.Customer;
import com.dienmay.customer.service.CustomerService;
import com.dienmay.orders.config.OrderProperties;
import com.dienmay.orders.dto.*;
import com.dienmay.orders.entity.*;
import com.dienmay.orders.security.CustomerActor;
import com.dienmay.orders.service.*;
import com.dienmay.orders.web.OrderController;
import com.dienmay.orders.web.VnpayIpnController;
import com.dienmay.storefront.cart.CartService;
import com.dienmay.storefront.dto.CartView;
import com.dienmay.support.ActiveEmployeeWebFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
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
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({VnpayIpnController.class, OrderController.class})
@Import({SecurityConfig.class, VnpayWebSecurityTest.Time.class})
class VnpayWebSecurityTest extends ActiveEmployeeWebFixture {
    @TestConfiguration static class Time { @Bean Clock clock() { return Clock.system(ZoneId.of("Asia/Ho_Chi_Minh")); } }

    @Autowired MockMvc mvc;
    @MockitoBean VnpayPaymentService vnpay;
    @MockitoBean com.dienmay.marketing.service.VoucherService vouchers;
    @MockitoBean GuestOrderPlacementService guestPlacement;
    @MockitoBean OrderPlacementService placement;
    @MockitoBean OrderLifecycleService lifecycle;
    @MockitoBean OrderQueryService queries;
    @MockitoBean CheckoutPageService pages;
    @MockitoBean CustomerService customers;
    @MockitoBean CartService carts;
    @MockitoBean OrderProperties properties;

    MockHttpSession customerSession;

    @BeforeEach
    void setup() {
        Customer c = new Customer();
        ReflectionTestUtils.setField(c, "id", 1L);
        c.setEmail("a@example.test");
        c.setPasswordHash("hash");
        c.setFullName("Khách A");
        var principal = new CustomerUserDetails(c);
        customerSession = new MockHttpSession();
        customerSession.setAttribute(SecurityConfig.CUSTOMER_CONTEXT,
                new SecurityContextImpl(UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities())));
        when(carts.view(any())).thenReturn(new CartView(List.of(), BigDecimal.ZERO, false));
    }

    @Test
    void vnpayIpn_getWithoutBrowserSession_permittedAndReturnsJson() throws Exception {
        when(vnpay.handleIpn(any())).thenReturn(VnpayIpnResponse.confirmSuccess());
        mvc.perform(get("/api/payments/vnpay/ipn").param("vnp_TxnRef", "REF1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.RspCode").value("00"))
                .andExpect(jsonPath("$.Message").value("Confirm Success"));
    }

    @Test
    void vnpayIpn_postMethod_deniedBySecurityFilterChain() throws Exception {
        mvc.perform(post("/api/payments/vnpay/ipn").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
        verifyNoInteractions(vnpay);
    }

    @Test
    void startVnpay_ownerWithCsrf_redirectsToSignedGatewayUrl() throws Exception {
        when(vnpay.initiateAttempt(eq("DH-1"), eq(new CustomerActor(1L)), any()))
                .thenReturn(new VnpayPaymentService.InitiationResult("REF1", "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html?vnp_TxnRef=REF1"));
        mvc.perform(post("/checkout/pay/DH-1/vnpay").session(customerSession).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("https://sandbox.vnpayment.vn/paymentv2/vpcpay.html?vnp_TxnRef=REF1"));
    }

    @Test
    void startVnpay_missingCsrf_returnsForbidden() throws Exception {
        mvc.perform(post("/checkout/pay/DH-1/vnpay").session(customerSession))
                .andExpect(status().isForbidden());
        verifyNoInteractions(vnpay);
    }

    @Test
    void vnpayReturn_processingIpn_rendersWaitingViewWithoutCallingLifecyclePay() throws Exception {
        when(vnpay.inspectReturn(any(), eq(new CustomerActor(1L)), any()))
                .thenReturn(new VnpayReturnView(true, "DH-1", "REF1", "PROCESSING_IPN",
                        "Hệ thống đang chờ xác nhận giao dịch chính thức từ máy chủ VNPAY (IPN).", new BigDecimal("9500000")));
        mvc.perform(get("/checkout/pay/vnpay/return").session(customerSession).param("vnp_TxnRef", "REF1"))
                .andExpect(status().isOk())
                .andExpect(view().name("storefront/orders/vnpay-return"))
                .andExpect(content().string(containsString("Đang chờ xác nhận từ VNPAY (IPN)")));
        verifyNoInteractions(lifecycle);
    }

    @Test
    void payPage_vnpaySandboxMode_showsVnpayButtonAndHidesSimulatedButton() throws Exception {
        var vnpayCfg = new OrderProperties.Vnpay();
        vnpayCfg.setTmnCode("DEMOTMN1");
        vnpayCfg.setHashSecret("TESTSECRET");
        when(properties.isVnpaySandboxMode()).thenReturn(true);
        when(properties.isOnlineCheckoutAvailable()).thenReturn(true);
        when(properties.getVnpay()).thenReturn(vnpayCfg);
        var order = new OrderView(
                10L, "DH-VNP", OrderStatus.PENDING_PAYMENT, "CN Hà Nội", DeliveryType.DELIVERY,
                OrderPaymentMethod.ONLINE, "Khách A", "0912345678", "123 HN", null,
                "GIAM500", new BigDecimal("10000000"), new BigDecimal("500000"), new BigDecimal("9500000"),
                LocalDateTime.now().plusMinutes(15), LocalDateTime.now(), null, null, BigDecimal.ZERO, List.of(), List.of());
        when(queries.get("DH-VNP", new CustomerActor(1L))).thenReturn(order);

        mvc.perform(get("/checkout/pay/DH-VNP").session(customerSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/checkout/pay/DH-VNP/vnpay")))
                .andExpect(content().string(containsString("Thanh toán qua VNPAY Sandbox")))
                .andExpect(content().string(not(containsString("Thanh toán thành công"))));
    }
}
