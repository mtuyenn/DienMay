package com.dienmay.loyalty;

import com.dienmay.config.SecurityConfig;
import com.dienmay.customer.auth.CustomerUserDetails;
import com.dienmay.customer.entity.Customer;
import com.dienmay.loyalty.dto.LoyaltyViews.*;
import com.dienmay.loyalty.dto.RewardDeliveryForm;
import com.dienmay.loyalty.service.LoyaltyService;
import com.dienmay.loyalty.service.RewardCatalogService;
import com.dienmay.loyalty.dto.RewardForm;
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
    @MockitoBean RewardCatalogService catalog;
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
    @Test void adminCanOpenNewAndEditGiftFormsAndSeeCatalogControls()throws Exception{
        var form=new RewardForm();form.setName("Quà mẫu");form.setDescription("Dụng cụ bếp");form.setPointsCost(1000L);form.setReferenceValue(new BigDecimal("25000"));
        when(catalog.newForm(any())).thenReturn(new RewardForm());when(catalog.edit(eq(1L),any())).thenReturn(new RewardCatalogService.Editor(form,kettle.imageUrl(),3));
        when(loyalty.rewardsForAdmin(any())).thenReturn(List.of(kettle));when(loyalty.redemptionsForAdmin(any())).thenReturn(List.of());
        mvc.perform(get("/admin/rewards").with(user(InventoryTestUsers.user("ADMIN",1,1)))).andExpect(status().isOk()).andExpect(content().string(containsString("/admin/rewards/new"))).andExpect(content().string(containsString("/admin/rewards/catalog/1/edit")));
        mvc.perform(get("/admin/rewards/new").with(user(InventoryTestUsers.user("ADMIN",1,1)))).andExpect(status().isOk()).andExpect(content().string(containsString("multipart/form-data"))).andExpect(content().string(containsString("name=\"photo\"")));
        mvc.perform(get("/admin/rewards/catalog/1/edit").with(user(InventoryTestUsers.user("ADMIN",1,1)))).andExpect(status().isOk()).andExpect(content().string(containsString(kettle.imageUrl())));
    }
    @Test void giftChangesRequireAdminCsrfAndValidInput()throws Exception{
        when(catalog.newForm(any())).thenReturn(new RewardForm());
        mvc.perform(multipart("/admin/rewards/catalog").file("photo",new byte[]{1}).with(user(InventoryTestUsers.user("ADMIN",1,1)))).andExpect(status().isForbidden());
        mvc.perform(get("/admin/rewards/new").with(user(InventoryTestUsers.user("SHIPPER",1,1)))).andExpect(status().isForbidden());
        mvc.perform(multipart("/admin/rewards/catalog").with(user(InventoryTestUsers.user("ADMIN",1,1))).with(csrf()).param("name","Tên còn giữ").param("pointsCost","-1"))
                .andExpect(status().isOk()).andExpect(model().attributeHasFieldErrors("rewardForm","pointsCost","description","referenceValue"))
                .andExpect(result->org.assertj.core.api.Assertions.assertThat(org.springframework.web.util.HtmlUtils.htmlUnescape(result.getResponse().getContentAsString())).contains("Tên còn giữ"));
        verify(catalog,never()).create(any(),any(),any());
        mvc.perform(post("/admin/rewards/catalog/1/visibility").with(user(InventoryTestUsers.user("ADMIN",1,1))).with(csrf()).param("active","false")).andExpect(redirectedUrl("/admin/rewards"));verify(catalog).visibility(eq(1L),eq(false),any());
    }
    @Test void validGiftUploadUsesServiceAndReturnsToList()throws Exception{
        var photo=new org.springframework.mock.web.MockMultipartFile("photo","gift.jpg","image/jpeg",new byte[]{1,2,3});
        mvc.perform(multipart("/admin/rewards/catalog").file(photo).with(user(InventoryTestUsers.user("ADMIN",1,1))).with(csrf())
                .param("name","Thìa bếp").param("description","Thìa nấu ăn").param("pointsCost","1000").param("referenceValue","25000").param("initialStock","5").param("active","true"))
                .andExpect(redirectedUrl("/admin/rewards")).andExpect(flash().attributeExists("success"));verify(catalog).create(any(RewardForm.class),any(),any());
    }
    @Test void multipartFailureReturnsToGiftFormInsteadOfProductManagement()throws Exception{
        when(catalog.create(any(),any(),any())).thenThrow(new org.springframework.web.multipart.MaxUploadSizeExceededException(2097152));
        mvc.perform(multipart("/admin/rewards/catalog").file("photo",new byte[]{1}).with(user(InventoryTestUsers.user("ADMIN",1,1))).with(csrf())
                .param("name","Quà bếp").param("description","Dụng cụ nấu ăn").param("pointsCost","1000").param("referenceValue","25000"))
                .andExpect(redirectedUrl("/admin/rewards/new")).andExpect(flash().attributeExists("error"));
    }
    @Test void voucherRewardShowsConditionsAndNoShippingAddressForm()throws Exception{
        var coupon=new Reward(2,"Voucher giảm 30%","Ưu đãi thành viên","confirmation_number",40000,new BigDecimal("1000000"),10,true,UUID.randomUUID().toString(),null,new VoucherOffer(30,new BigDecimal("5000000"),new BigDecimal("1000000"),30));
        var delivery=new RewardDeliveryForm();when(loyalty.checkout(7,2)).thenReturn(new RedemptionCheckout(coupon,100000,delivery));
        mvc.perform(get("/account/points/redeem/2").session(session)).andExpect(status().isOk()).andExpect(content().string(containsString("5.000.000")))
                .andExpect(content().string(containsString("1.000.000"))).andExpect(content().string(not(containsString("data-address-province"))));
        var owned=new com.dienmay.loyalty.service.OwnedVoucherService.Owned(1,"LP-TEST",7,30,new BigDecimal("5000000"),new BigDecimal("1000000"),LocalDateTime.now().plusDays(30),null,"AVAILABLE",true);
        when(loyalty.wallet(7)).thenReturn(List.of(owned));mvc.perform(get("/account/points").session(session)).andExpect(status().isOk()).andExpect(content().string(containsString("LP-TEST"))).andExpect(content().string(containsString("Ví voucher")));
    }
}
