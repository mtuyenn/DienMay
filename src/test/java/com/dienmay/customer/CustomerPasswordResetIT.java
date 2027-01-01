package com.dienmay.customer;

import com.dienmay.customer.dto.RegistrationForm;
import com.dienmay.customer.reset.PasswordResetMailer;
import com.dienmay.customer.service.CustomerPasswordResetService;
import com.dienmay.customer.service.CustomerService;
import com.dienmay.support.MySqlIntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import java.util.UUID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
class CustomerPasswordResetIT extends MySqlIntegrationTestBase {
    @Autowired MockMvc mvc;
    @Autowired CustomerService customers;
    @Autowired CustomerPasswordResetService resets;
    @MockitoBean PasswordResetMailer mailer;

    @Test
    void fullFlow_phoneResetLink_updatesPasswordRevokesOldSessionAndBlocksReuse() throws Exception {
        String phone = "09" + String.format("%08d", Math.floorMod(UUID.randomUUID().getMostSignificantBits(), 100000000));
        String email = "reset-" + UUID.randomUUID() + "@example.com";
        RegistrationForm form = new RegistrationForm();
        form.setFullName("Khách Quên Mật Khẩu");
        form.setPhone(phone);
        form.setEmail(email);
        form.setPassword("OldPass@123");
        form.setConfirmPassword("OldPass@123");
        customers.register(form);

        // Đăng nhập bằng mật khẩu cũ để tạo session đang hoạt động.
        MockHttpSession oldSession = (MockHttpSession) mvc.perform(post("/customer/login").with(csrf())
                        .param("username", phone).param("password", "OldPass@123"))
                .andExpect(status().is3xxRedirection())
                .andReturn().getRequest().getSession(false);
        assertThat(oldSession).isNotNull();
        mvc.perform(get("/account").session(oldSession)).andExpect(status().isOk());

        // Yêu cầu đặt lại mật khẩu bằng SĐT -> hệ thống gửi link về Email thật đã đăng ký.
        mvc.perform(post("/customer/forgot-password").with(csrf()).param("identifier", phone))
                .andExpect(redirectedUrl("/customer/forgot-password"));

        ArgumentCaptor<String> urlCaptor = ArgumentCaptor.forClass(String.class);
        verify(mailer).sendResetLink(eq(email), eq("Khách Quên Mật Khẩu"), urlCaptor.capture(), anyInt());
        String resetUrl = urlCaptor.getValue();
        String token = resetUrl.substring(resetUrl.indexOf("token=") + 6);
        assertThat(resets.isTokenValid(token)).isTrue();

        // Đặt lại mật khẩu mới bằng token hợp lệ.
        mvc.perform(post("/customer/reset-password").with(csrf())
                        .param("token", token)
                        .param("password", "NewPass@2026")
                        .param("confirmPassword", "NewPass@2026"))
                .andExpect(redirectedUrl("/customer/login"));

        // Token đã dùng không thể dùng lại lần 2.
        assertThat(resets.isTokenValid(token)).isFalse();

        // Phiên cũ lập tức bị thu hồi bởi CustomerSessionFilter.
        mvc.perform(get("/account").session(oldSession)).andExpect(status().isForbidden());

        // Mật khẩu cũ không đăng nhập được nữa, mật khẩu mới đăng nhập thành công.
        mvc.perform(post("/customer/login").with(csrf()).param("username", phone).param("password", "OldPass@123"))
                .andExpect(redirectedUrl("/customer/login?error"));
        MockHttpSession newSession = (MockHttpSession) mvc.perform(post("/customer/login").with(csrf())
                        .param("username", phone).param("password", "NewPass@2026"))
                .andExpect(status().is3xxRedirection())
                .andReturn().getRequest().getSession(false);
        mvc.perform(get("/account").session(newSession)).andExpect(status().isOk());
    }
}
