package com.dienmay.loyalty;

import com.dienmay.config.SecurityConfig;
import com.dienmay.customer.auth.CustomerUserDetails;
import com.dienmay.customer.entity.Customer;
import com.dienmay.loyalty.dto.LoyaltyViews.*;
import com.dienmay.loyalty.dto.RewardDeliveryForm;
import com.dienmay.loyalty.service.LoyaltyService;
import com.dienmay.loyalty.web.*;
import com.dienmay.support.InventoryTestUsers;
import org.junit.jupiter.api.*;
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
import java.time.LocalDateTime;
import java.util.*;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({LoyaltyController.class,RewardAdminController.class})
@Import(SecurityConfig.class)
class LoyaltyWebTest extends com.dienmay.support.ActiveEmployeeWebFixture {
    @Autowired MockMvc mvc;
    @MockitoBean LoyaltyService loyalty;
    MockHttpSession session;
    Reward kettle;

    @BeforeEach void fixture(){
        var c=new Customer();ReflectionTestUtils.setField(c,"id",7L);c.setEmail("loyalty@example.test");c.setPasswordHash("hash");c.setFullName("Khách thành viên");
        var principal=new CustomerUserDetails(c);session=new MockHttpSession();
        session.setAttribute(SecurityConfig.CUSTOMER_CONTEXT,new SecurityContextImpl(UsernamePasswordAuthenticationToken.authenticated(principal,null,principal.getAuthorities())));
        kettle=new Reward(1,"Bình siêu tốc","Quà bếp nhỏ","water_drop",10000,new BigDecimal("250000"),3,true,UUID.randomUUID().toString(),"/images/rewards/electric-kettle.jpg");
        when(loyalty.account(7)).thenReturn(new Account(10000,List.of(kettle),List.of(new Entry(1,10000,"Tích điểm đơn DH-TEST",LocalDateTime.now())),List.of(new Redemption(3,7,"Khách","0912345678",1,"Bình siêu tốc",10000,"PENDING",LocalDateTime.now()))));
    }
    @Test void accountRendersBalanceCatalogHistoryAndCsrfProtectedActions()throws Exception{
        mvc.perform(get("/account/points").session(session)).andExpect(status().isOk())
                .andExpect(content().string(containsString("10.000"))).andExpect(content().string(containsString("Bình siêu tốc")))
                .andExpect(content().string(containsString("/account/points/redeem"))).andExpect(content().string(containsString("Tích điểm đơn DH-TEST")))
                .andExpect(content().string(containsString("_csrf")));
    }
    @Test void emptyAccountAndNegativeBalanceRenderWithoutErrors()throws Exception{
        when(loyalty.account(7)).thenReturn(new Account(-400,List.of(kettle),List.of(),List.of()));
        mvc.perform(get("/account/points").session(session)).andExpect(status().isOk())
                .andExpect(content().string(containsString("400"))).andExpect(content().string(containsString("Chưa đủ điểm")));
    }
    @Test void redemptionUsesAuthenticatedOwnerAndRequiresCsrf()throws Exception{
        mvc.perform(post("/account/points/redeem").session(session).param("rewardId","1").param("requestToken",kettle.requestToken()))
                .andExpect(status().isForbidden());verify(loyalty,never()).redeem(anyLong(),anyLong(),anyString(),any());
        mvc.perform(post("/account/points/redeem").session(session).with(csrf()).param("rewardId","1").param("requestToken",kettle.requestToken()).param("customerId","999"))
                .andExpect(redirectedUrl("/account/points"));verify(loyalty).redeem(eq(7L),eq(1L),eq(kettle.requestToken()),any(RewardDeliveryForm.class));
    }
    @Test void anonymousIsRedirectedAndCustomerCannotAdministerGifts()throws Exception{
        mvc.perform(get("/account/points")).andExpect(redirectedUrl("http://localhost/customer/login"));
        mvc.perform(get("/admin/rewards").session(session).with(user(InventoryTestUsers.user("CUSTOMER",1,1)))).andExpect(status().isForbidden());
        verify(loyalty,never()).rewardsForAdmin(any());
    }
    @Test void adminCanRenderAndFulfillOrCancelPendingRedemptions()throws Exception{
        when(loyalty.rewardsForAdmin(any())).thenReturn(List.of(kettle));
        when(loyalty.redemptionsForAdmin(any())).thenReturn(List.of(new Redemption(3,7,"Khách","0912345678",1,"Bình siêu tốc",10000,"PENDING",LocalDateTime.now())));
        mvc.perform(get("/admin/rewards").with(user(InventoryTestUsers.user("ADMIN",1,1)))).andExpect(status().isOk())
                .andExpect(content().string(containsString("/admin/rewards/3/fulfill"))).andExpect(content().string(containsString("/admin/rewards/stock/1")));
        mvc.perform(post("/admin/rewards/3/fulfill").with(user(InventoryTestUsers.user("ADMIN",1,1))).with(csrf())).andExpect(redirectedUrl("/admin/rewards"));
        verify(loyalty).process(eq(3L),eq("fulfill"),any());
    }
    @Test void checkoutShowsRealPhotoAndPrefillsDeliveryAddress()throws Exception{
        var form=new RewardDeliveryForm();form.setDeliveryMethod("DELIVERY");form.setReceiverName("Người nhận quà");
        form.setReceiverPhone("0912345678");form.setDeliveryAddress("123 Đường mẫu, Hà Nội");
        when(loyalty.checkout(7,1)).thenReturn(new RedemptionCheckout(kettle,10000,form));
        mvc.perform(get("/account/points/redeem/1").session(session)).andExpect(status().isOk())
                .andExpect(content().string(containsString("/images/rewards/electric-kettle.jpg")))
                .andExpect(result->org.assertj.core.api.Assertions.assertThat(org.springframework.web.util.HtmlUtils.htmlUnescape(result.getResponse().getContentAsString()))
                        .contains("Người nhận quà","123 Đường mẫu, Hà Nội"))
                .andExpect(content().string(containsString("Miễn phí"))).andExpect(content().string(containsString("name=\"requestToken\"")));
    }
    @Test void shippingDetailsBelongToAuthenticatedCustomerAndValidationErrorsKeepForm()throws Exception{
        var captor=org.mockito.ArgumentCaptor.forClass(RewardDeliveryForm.class);
        mvc.perform(post("/account/points/redeem").session(session).with(csrf()).param("rewardId","1").param("requestToken",kettle.requestToken())
                .param("customerId","999").param("deliveryMethod","DELIVERY").param("receiverName","Người nhận")
                .param("receiverPhone","0912345678").param("deliveryAddress","123 Hà Nội"))
                .andExpect(redirectedUrl("/account/points"));
        verify(loyalty).redeem(eq(7L),eq(1L),eq(kettle.requestToken()),captor.capture());
        org.assertj.core.api.Assertions.assertThat(captor.getValue().getDeliveryAddress()).isEqualTo("123 Hà Nội");
        when(loyalty.redeem(eq(7L),eq(1L),anyString(),any(RewardDeliveryForm.class))).thenThrow(new com.dienmay.common.exception.BusinessException("Địa chỉ không hợp lệ"));
        mvc.perform(post("/account/points/redeem").session(session).with(csrf()).param("rewardId","1").param("requestToken",kettle.requestToken()).param("deliveryMethod","DELIVERY"))
                .andExpect(redirectedUrl("/account/points/redeem/1")).andExpect(flash().attributeExists("deliveryForm","error"));
    }
    @Test void shippedGiftShowsCarrierAndCustomerReceiptConfirmation()throws Exception{
        var shipping=new Redemption(8,7,"Khách","0912345678",1,"Bình siêu tốc",10000,"SHIPPING",LocalDateTime.now(),
                "DELIVERY","Người nhận","0912345678","123 Đường mẫu, Hà Nội","Giao hàng mẫu","VD-123",LocalDateTime.now(),null,BigDecimal.ZERO);
        when(loyalty.account(7)).thenReturn(new Account(0,List.of(kettle),List.of(),List.of(shipping)));
        mvc.perform(get("/account/points").session(session)).andExpect(status().isOk())
                .andExpect(content().string(containsString("VD-123"))).andExpect(content().string(containsString("/account/points/8/received")))
                .andExpect(content().string(not(containsString("/account/points/8/cancel"))));
        mvc.perform(post("/account/points/8/received").session(session)).andExpect(status().isForbidden());
        mvc.perform(post("/account/points/8/received").session(session).with(csrf()).param("customerId","999")).andExpect(redirectedUrl("/account/points"));
        verify(loyalty).confirmReceived(7,8);
    }
    @Test void adminShippingRouteRequiresCsrfAndPassesTrackingDetails()throws Exception{
        mvc.perform(post("/admin/rewards/8/ship").with(user(InventoryTestUsers.user("ADMIN",1,1)))
                .param("shippingCarrier","Giao hàng mẫu").param("trackingCode","VD-123")).andExpect(status().isForbidden());
        mvc.perform(post("/admin/rewards/8/ship").with(user(InventoryTestUsers.user("ADMIN",1,1))).with(csrf())
                .param("shippingCarrier","Giao hàng mẫu").param("trackingCode","VD-123")).andExpect(redirectedUrl("/admin/rewards"));
        verify(loyalty).ship(eq(8L),eq("Giao hàng mẫu"),eq("VD-123"),any());
    }
}
