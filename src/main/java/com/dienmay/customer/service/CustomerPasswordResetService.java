package com.dienmay.customer.service;

import com.dienmay.common.exception.BusinessException;
import com.dienmay.customer.entity.Customer;
import com.dienmay.customer.entity.CustomerPasswordResetToken;
import com.dienmay.customer.repository.CustomerPasswordResetTokenRepository;
import com.dienmay.customer.repository.CustomerRepository;
import com.dienmay.customer.reset.PasswordResetMailer;
import com.dienmay.customer.reset.PasswordResetProperties;
import com.dienmay.customer.reset.PasswordResetRateLimiter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;

@Service
public class CustomerPasswordResetService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final CustomerRepository customers;
    private final CustomerPasswordResetTokenRepository tokens;
    private final PasswordEncoder encoder;
    private final PasswordResetMailer mailer;
    private final PasswordResetRateLimiter rateLimiter;
    private final PasswordResetProperties properties;
    private final Clock clock;

    public CustomerPasswordResetService(CustomerRepository customers,
                                        CustomerPasswordResetTokenRepository tokens,
                                        PasswordEncoder encoder,
                                        PasswordResetMailer mailer,
                                        PasswordResetRateLimiter rateLimiter,
                                        PasswordResetProperties properties,
                                        ObjectProvider<Clock> clockProvider) {
        this.customers = customers;
        this.tokens = tokens;
        this.encoder = encoder;
        this.mailer = mailer;
        this.rateLimiter = rateLimiter;
        this.properties = properties;
        this.clock = clockProvider.getIfAvailable(Clock::systemDefaultZone);
    }

    @Transactional
    public void requestReset(String rawIdentifier, String clientKey) {
        String input = rawIdentifier == null ? "" : rawIdentifier.strip();
        if (input.isEmpty() || input.length() > 254) {
            throw new BusinessException("Vui lòng nhập số điện thoại hoặc email đã đăng ký.");
        }
        String normalized = normalizeIdentifier(input);
        if (!rateLimiter.tryConsume("ip:" + (clientKey == null ? "unknown" : clientKey))
                || !rateLimiter.tryConsume("id:" + normalized)) {
            throw new BusinessException("Bạn vừa gửi quá nhiều yêu cầu đặt lại mật khẩu. Vui lòng thử lại sau ít phút.");
        }
        Optional<Customer> found = findByIdentifier(input);
        if (found.isEmpty()) {
            return;
        }
        Customer customer = found.get();
        if (!customer.isActive() || !isDeliverableEmail(customer.getEmail())) {
            return;
        }
        LocalDateTime now = LocalDateTime.now(clock);
        tokens.invalidateActiveForCustomer(customer.getId(), now);

        String rawToken = generateRawToken();
        CustomerPasswordResetToken record = new CustomerPasswordResetToken();
        record.setCustomer(customer);
        record.setTokenHash(sha256Hex(rawToken));
        record.setCreatedAt(now);
        record.setExpiresAt(now.plusMinutes(Math.max(5, properties.getExpiryMinutes())));
        tokens.save(record);

        String baseUrl = properties.getPublicBaseUrl() == null ? "http://localhost:8081" : properties.getPublicBaseUrl().replaceAll("/+$", "");
        String resetUrl = baseUrl + "/customer/reset-password?token=" + rawToken;
        mailer.sendResetLink(customer.getEmail(), customer.getFullName(), resetUrl, Math.max(5, properties.getExpiryMinutes()));
    }

    @Transactional(readOnly = true)
    public boolean isTokenValid(String rawToken) {
        if (rawToken == null || rawToken.isBlank() || rawToken.length() > 128) {
            return false;
        }
        LocalDateTime now = LocalDateTime.now(clock);
        return tokens.findByTokenHash(sha256Hex(rawToken.strip()))
                .filter(t -> t.getUsedAt() == null && t.getExpiresAt().isAfter(now) && t.getCustomer().isActive())
                .isPresent();
    }

    @Transactional
    public void resetPassword(String rawToken, String newPassword, String confirmPassword) {
        if (rawToken == null || rawToken.isBlank() || rawToken.length() > 128) {
            throw new BusinessException("Liên kết đặt lại mật khẩu không hợp lệ hoặc đã hết hạn.");
        }
        validatePassword(newPassword, confirmPassword);
        LocalDateTime now = LocalDateTime.now(clock);
        CustomerPasswordResetToken token = tokens.findForUpdateByTokenHash(sha256Hex(rawToken.strip()))
                .orElseThrow(() -> new BusinessException("Liên kết đặt lại mật khẩu không hợp lệ hoặc đã hết hạn."));
        if (token.getUsedAt() != null || !token.getExpiresAt().isAfter(now)) {
            throw new BusinessException("Liên kết đặt lại mật khẩu đã hết hạn hoặc đã được sử dụng.");
        }
        Customer customer = customers.findForUpdate(token.getCustomer().getId())
                .orElseThrow(() -> new BusinessException("Tài khoản không tồn tại hoặc đã bị khóa."));
        if (!customer.isActive()) {
            throw new BusinessException("Tài khoản không còn hoạt động.");
        }
        customer.setPasswordHash(encoder.encode(newPassword));
        customers.saveAndFlush(customer);
        token.setUsedAt(now);
        tokens.saveAndFlush(token);
        tokens.invalidateActiveForCustomer(customer.getId(), now);
    }

    @Scheduled(fixedDelay = 3600000L)
    @Transactional
    public void purgeExpiredTokens() {
        tokens.deleteExpiredBefore(LocalDateTime.now(clock).minusHours(24));
    }

    public static boolean isDeliverableEmail(String email) {
        if (email == null || email.isBlank() || !email.contains("@")) {
            return false;
        }
        String lower = email.strip().toLowerCase(Locale.ROOT);
        return !lower.endsWith(".local");
    }

    public static String sha256Hex(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 unavailable", exception);
        }
    }

    private Optional<Customer> findByIdentifier(String input) {
        if (input.contains("@")) {
            return customers.findByEmail(CustomerService.email(input));
        }
        String normalizedPhone = input.startsWith("+84") ? "0" + input.substring(3) : input;
        if (normalizedPhone.matches("0[35789][0-9]{8}")) {
            return customers.findByPhone(normalizedPhone);
        }
        return Optional.empty();
    }

    private String normalizeIdentifier(String input) {
        if (input.contains("@")) {
            return input.toLowerCase(Locale.ROOT);
        }
        return input.startsWith("+84") ? "0" + input.substring(3) : input;
    }

    private void validatePassword(String value, String confirm) {
        if (value == null || value.length() < 8 || value.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BusinessException("Mật khẩu mới tối thiểu 8 ký tự và tối đa 72 byte UTF-8.");
        }
        if (!value.equals(confirm)) {
            throw new BusinessException("Mật khẩu nhập lại không khớp.");
        }
    }

    private String generateRawToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
