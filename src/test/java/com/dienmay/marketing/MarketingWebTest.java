package com.dienmay.marketing;

import com.dienmay.config.SecurityConfig;
import com.dienmay.marketing.dto.CampaignView;
import com.dienmay.marketing.dto.VoucherView;
import com.dienmay.marketing.entity.ApprovalStatus;
import com.dienmay.marketing.entity.DiscountType;
import com.dienmay.marketing.service.PromotionCampaignService;
import com.dienmay.marketing.service.VoucherService;
import com.dienmay.marketing.web.MarketingController;
import com.dienmay.support.InventoryTestUsers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(MarketingController.class)
@Import(SecurityConfig.class)
class MarketingWebTest extends com.dienmay.support.ActiveEmployeeWebFixture {
    @Autowired MockMvc mvc;
    @MockitoBean com.dienmay.marketing.service.HeroBannerService banners;
    @MockitoBean VoucherService vouchers;
    @MockitoBean PromotionCampaignService campaigns;

    @ParameterizedTest
    @ValueSource(strings = {"STAFF", "WAREHOUSE"})
    void vouchers_nonMarketingRoles_returnsForbidden(String role) throws Exception {
        mvc.perform(get("/marketing/vouchers").with(user(InventoryTestUsers.user(role, 1, 1))))
                .andExpect(status().isForbidden());
        verifyNoInteractions(vouchers);
    }

    @Test
    void vouchers_adminCanApprove() throws Exception {
        var view = new VoucherView(1L, "SALE500K", "Ưu đãi 500K", null, DiscountType.FIXED_AMOUNT,
                new BigDecimal("500000"), null, new BigDecimal("5000000"), 50, 0,
                LocalDateTime.now(), LocalDateTime.now().plusDays(5), ApprovalStatus.PENDING_APPROVAL,
                "Quản trị viên", null, null, null, false);
        when(vouchers.list(null)).thenReturn(List.of(view));

        mvc.perform(get("/marketing/vouchers").with(user(InventoryTestUsers.user("ADMIN", 1, 10))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("SALE500K")))
                .andExpect(content().string(containsString("/vouchers/1/approve")));
    }

    @Test
    void approveVoucher_staffEvenWithCsrf_returnsForbidden() throws Exception {
        mvc.perform(post("/marketing/vouchers/1/approve")
                        .with(user(InventoryTestUsers.user("STAFF", 1, 10)))
                        .with(csrf()))
                .andExpect(status().isForbidden());
        verifyNoInteractions(vouchers);
    }

    @Test
    void approveVoucher_adminWithCsrf_approvesAndRedirects() throws Exception {
        mvc.perform(post("/marketing/vouchers/1/approve")
                        .with(user(InventoryTestUsers.user("ADMIN", 1, 1)))
                        .with(csrf()))
                .andExpect(redirectedUrl("/marketing/vouchers"));
        verify(vouchers).approve(1L, 1L);
    }

    @Test
    void campaigns_adminRole_showsBelowCostWarningAndStaffCannotEnter() throws Exception {
        var adminRow = new CampaignView(2L, "KM-20261221-00002", "Flash Sale Tivi", com.dienmay.marketing.entity.CampaignPlacement.FLASH_SALE, 5L, "TV-01", "Tivi OLED",
                new BigDecimal("20000000"), new BigDecimal("15000000"), new BigDecimal("16000000"), true, new BigDecimal("-1000000"),
                20, 0, LocalDateTime.now(), LocalDateTime.now().plusDays(2), ApprovalStatus.PENDING_APPROVAL,
                "Quản trị viên", null, null, null, false);
        when(campaigns.list(null)).thenReturn(List.of(adminRow));
        when(campaigns.productOptions()).thenReturn(List.of());

        mvc.perform(get("/marketing/campaigns").with(user(InventoryTestUsers.user("ADMIN", 1, 1))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Dưới giá vốn")))
                .andExpect(content().string(containsString("Vẫn duyệt (bán lỗ)")));
        mvc.perform(get("/marketing/campaigns").with(user(InventoryTestUsers.user("STAFF", 1, 10))))
                .andExpect(status().isForbidden());
    }

    @Test
    void createCampaign_adminMultiProductPercent_callsSubmitBatch() throws Exception {
        when(campaigns.submitBatch(any(), eq(1L))).thenReturn(List.of(10L, 11L));

        mvc.perform(post("/marketing/campaigns")
                        .with(user(InventoryTestUsers.user("ADMIN", 1, 1)))
                        .with(csrf())
                        .param("name", "Giảm 50% Đồ Gia Dụng")
                        .param("placement", "FLASH_SALE")
                        .param("discountPercent", "50")
                        .param("quotaLimit", "30")
                        .param("startsAt", "2027-01-01T08:00")
                        .param("endsAt", "2027-01-15T23:59")
                        .param("autoApprove", "true")
                        .param("productIds", "1", "2"))
                .andExpect(redirectedUrl("/marketing/campaigns"))
                .andExpect(flash().attributeExists("success"));
        verify(campaigns).submitBatch(any(), eq(1L));
    }
}
