package com.dienmay.customer.reset;

public interface PasswordResetMailer {
    void sendResetLink(String toEmail, String customerName, String resetUrl, int expiryMinutes);
}
