package com.dienmay.customer;

import com.dienmay.common.exception.BusinessException;
import com.dienmay.customer.entity.Customer;
import com.dienmay.customer.entity.CustomerPasswordResetToken;
import com.dienmay.customer.repository.CustomerPasswordResetTokenRepository;
import com.dienmay.customer.repository.CustomerRepository;
import com.dienmay.customer.reset.PasswordResetMailer;
import com.dienmay.customer.reset.PasswordResetProperties;
import com.dienmay.customer.reset.PasswordResetRateLimiter;
import com.dienmay.customer.service.CustomerPasswordResetService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.time.*;
import java.util.Optional;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CustomerPasswordResetServiceTest {
    private CustomerRepository customers;
    private CustomerPasswordResetTokenRepository tokens;
    private PasswordEncoder encoder;
    private PasswordResetMailer mailer;
    private PasswordResetProperties properties;
    private Clock fixedClock;
    private CustomerPasswordResetService service;

    @BeforeEach
    void setup() {
        customers = mock(CustomerRepository.class);
        tokens = mock(CustomerPasswordResetTokenRepository.class);
        encoder = new BCryptPasswordEncoder();
        mailer = mock(PasswordResetMailer.class);
        properties = new PasswordResetProperties();
        properties.setPublicBaseUrl("https://dienmaynhatnam.vn/");
        properties.setExpiryMinutes(15);
        properties.setMaxRequestsPerWindow(2);
        properties.setWindowMinutes(15);
        fixedClock = Clock.fixed(Instant.parse("2026-12-20T10:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"));
        PasswordResetRateLimiter limiter = new PasswordResetRateLimiter(fixedClock, properties);
        @SuppressWarnings("unchecked")
        ObjectProvider<Clock> clockProvider = mock(ObjectProvider.class);
        when(clockProvider.getIfAvailable(any())).thenReturn(fixedClock);
        service = new CustomerPasswordResetService(customers, tokens, encoder, mailer, limiter, properties, clockProvider);
    }

    private Customer activeCustomer(String email, String phone) {
        Customer c = new Customer();
        c.setEmail(email);
        c.setPhone(phone);
        c.setFullName("Nguyễn Văn Nam");
        c.setPasswordHash(encoder.encode("OldPass@123"));
        c.setActive(true);
        return c;
    }

    @Test
    void requestReset_validPhoneWithRealEmail_createsHashedTokenAndSendsEmail() {
        Customer c = activeCustomer("nam@gmail.com", "0912345678");
        when(customers.findByPhone("0912345678")).thenReturn(Optional.of(c));

        service.requestReset("+84912345678", "127.0.0.1");

        ArgumentCaptor<CustomerPasswordResetToken> tokenCaptor = ArgumentCaptor.forClass(CustomerPasswordResetToken.class);
        verify(tokens).save(tokenCaptor.capture());
        ArgumentCaptor<String> urlCaptor = ArgumentCaptor.forClass(String.class);
        verify(mailer).sendResetLink(eq("nam@gmail.com"), eq("Nguyễn Văn Nam"), urlCaptor.capture(), eq(15));

        String url = urlCaptor.getValue();
        assertThat(url).startsWith("https://dienmaynhatnam.vn/customer/reset-password?token=");
        String rawToken = url.substring(url.indexOf("token=") + 6);
        assertThat(tokenCaptor.getValue().getTokenHash())
                .isEqualTo(CustomerPasswordResetService.sha256Hex(rawToken))
                .isNotEqualTo(rawToken);
        assertThat(tokenCaptor.getValue().getExpiresAt())
                .isEqualTo(LocalDateTime.now(fixedClock).plusMinutes(15));
    }

    @Test
    void requestReset_phoneOnlyLocalEmail_doesNotSendEmailOrCreateToken() {
        Customer phoneOnly = activeCustomer("phone-0912345678@customer.dienmaynhatnam.local", "0912345678");
        when(customers.findByPhone("0912345678")).thenReturn(Optional.of(phoneOnly));

        service.requestReset("0912345678", "127.0.0.1");

        verify(tokens, never()).save(any());
        verifyNoInteractions(mailer);
    }

    @Test
    void requestReset_unknownIdentifier_completesSilentlyWithoutEmail() {
        when(customers.findByEmail("missing@gmail.com")).thenReturn(Optional.empty());

        service.requestReset("missing@gmail.com", "127.0.0.1");

        verify(tokens, never()).save(any());
        verifyNoInteractions(mailer);
    }

    @Test
    void requestReset_exceedsRateLimit_throwsBusinessException() {
        when(customers.findByEmail("nam@gmail.com")).thenReturn(Optional.empty());
        service.requestReset("nam@gmail.com", "10.0.0.1");
        service.requestReset("nam@gmail.com", "10.0.0.1");

        assertThatThrownBy(() -> service.requestReset("nam@gmail.com", "10.0.0.1"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("quá nhiều yêu cầu");
    }

    @Test
    void resetPassword_validToken_updatesPasswordAndMarksTokenUsed() {
        Customer c = activeCustomer("nam@gmail.com", "0912345678");
        CustomerPasswordResetToken token = new CustomerPasswordResetToken();
        token.setCustomer(c);
        token.setTokenHash(CustomerPasswordResetService.sha256Hex("valid-raw-token"));
        token.setExpiresAt(LocalDateTime.now(fixedClock).plusMinutes(10));
        when(tokens.findForUpdateByTokenHash(token.getTokenHash())).thenReturn(Optional.of(token));
        when(customers.findForUpdate(any())).thenReturn(Optional.of(c));

        service.resetPassword("valid-raw-token", "NewSecure@2026", "NewSecure@2026");

        assertThat(encoder.matches("NewSecure@2026", c.getPasswordHash())).isTrue();
        assertThat(token.getUsedAt()).isEqualTo(LocalDateTime.now(fixedClock));
        verify(customers).saveAndFlush(c);
        verify(tokens).saveAndFlush(token);
    }

    @Test
    void resetPassword_expiredOrUsedToken_throwsBusinessException() {
        Customer c = activeCustomer("nam@gmail.com", "0912345678");
        CustomerPasswordResetToken expired = new CustomerPasswordResetToken();
        expired.setCustomer(c);
        expired.setTokenHash(CustomerPasswordResetService.sha256Hex("expired-token"));
        expired.setExpiresAt(LocalDateTime.now(fixedClock).minusMinutes(1));
        when(tokens.findForUpdateByTokenHash(expired.getTokenHash())).thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> service.resetPassword("expired-token", "NewSecure@2026", "NewSecure@2026"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("hết hạn");
        verify(customers, never()).saveAndFlush(any());
    }

    @Test
    void resetPassword_mismatchedOrShortPassword_throwsBusinessException() {
        assertThatThrownBy(() -> service.resetPassword("any-token", "short", "short"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("tối thiểu 8 ký tự");
        assertThatThrownBy(() -> service.resetPassword("any-token", "NewSecure@2026", "Different@2026"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("không khớp");
        verifyNoInteractions(tokens, customers);
    }
}
