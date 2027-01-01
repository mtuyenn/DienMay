package com.dienmay.customer;

import com.dienmay.common.exception.BusinessException;
import com.dienmay.config.SecurityConfig;
import com.dienmay.customer.service.CustomerPasswordResetService;
import com.dienmay.customer.web.CustomerPasswordResetController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(CustomerPasswordResetController.class)
@Import(SecurityConfig.class)
class CustomerPasswordResetWebTest extends com.dienmay.support.ActiveEmployeeWebFixture {
    @Autowired MockMvc mvc;
    @MockitoBean CustomerPasswordResetService resets;

    @Test
    void forgotForm_anonymous_rendersFormWithNoStoreHeader() throws Exception {
        mvc.perform(get("/customer/forgot-password"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().string(containsString("Quên mật khẩu")));
    }

    @Test
    void requestReset_missingCsrf_returnsForbidden() throws Exception {
        mvc.perform(post("/customer/forgot-password").param("identifier", "0912345678"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(resets);
    }

    @Test
    void requestReset_validPostWithCsrf_redirectsWithNeutralMessage() throws Exception {
        mvc.perform(post("/customer/forgot-password").with(csrf()).param("identifier", "0912345678"))
                .andExpect(redirectedUrl("/customer/forgot-password"))
                .andExpect(flash().attribute("resetRequested", true));
        verify(resets).requestReset(eq("0912345678"), any());
    }

    @Test
    void resetForm_validToken_rendersPasswordForm() throws Exception {
        when(resets.isTokenValid("good-token")).thenReturn(true);
        mvc.perform(get("/customer/reset-password").param("token", "good-token"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().string(containsString("Lưu mật khẩu mới")));
    }

    @Test
    void resetForm_invalidToken_rendersExpiredNoticeWithoutForm() throws Exception {
        when(resets.isTokenValid("bad-token")).thenReturn(false);
        mvc.perform(get("/customer/reset-password").param("token", "bad-token"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Liên kết không còn hiệu lực")))
                .andExpect(content().string(not(containsString("Lưu mật khẩu mới"))));
    }

    @Test
    void completeReset_validPostWithCsrf_redirectsToLoginWithSuccess() throws Exception {
        mvc.perform(post("/customer/reset-password").with(csrf())
                        .param("token", "good-token")
                        .param("password", "NewPass@2026")
                        .param("confirmPassword", "NewPass@2026"))
                .andExpect(redirectedUrl("/customer/login"))
                .andExpect(flash().attribute("success", containsString("thành công")));
        verify(resets).resetPassword("good-token", "NewPass@2026", "NewPass@2026");
    }

    @Test
    void completeReset_invalidPassword_rendersErrorWithoutEchoingPassword() throws Exception {
        doThrow(new BusinessException("Mật khẩu nhập lại không khớp."))
                .when(resets).resetPassword("good-token", "NewPass@2026", "WrongPass");
        when(resets.isTokenValid("good-token")).thenReturn(true);
        mvc.perform(post("/customer/reset-password").with(csrf())
                        .param("token", "good-token")
                        .param("password", "NewPass@2026")
                        .param("confirmPassword", "WrongPass"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Mật khẩu nhập lại không khớp.")))
                .andExpect(content().string(not(containsString("NewPass@2026"))));
    }
}
