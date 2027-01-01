package com.dienmay.customer.reset;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;

@Component
public class SmtpPasswordResetMailer implements PasswordResetMailer {
    private static final Logger log = LoggerFactory.getLogger(SmtpPasswordResetMailer.class);
    private final ObjectProvider<JavaMailSender> mailSenders;
    private final PasswordResetProperties properties;
    private final String mailHost;

    public SmtpPasswordResetMailer(ObjectProvider<JavaMailSender> mailSenders,
                                   PasswordResetProperties properties,
                                   @Value("${spring.mail.host:}") String mailHost) {
        this.mailSenders = mailSenders;
        this.properties = properties;
        this.mailHost = mailHost;
    }

    @Override
    public void sendResetLink(String toEmail, String customerName, String resetUrl, int expiryMinutes) {
        JavaMailSender sender = mailSenders.getIfAvailable();
        if (sender == null || mailHost == null || mailHost.isBlank()) {
            log.warn("SMTP chưa được cấu hình (spring.mail.host trống), bỏ qua gửi email đặt lại mật khẩu.");
            return;
        }
        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(properties.getFromAddress(), properties.getFromName());
            helper.setTo(toEmail);
            helper.setSubject("Đặt lại mật khẩu tài khoản Thế Giới Điện Máy");
            helper.setText(plainBody(customerName, resetUrl, expiryMinutes), htmlBody(customerName, resetUrl, expiryMinutes));
            sender.send(message);
        } catch (MailException | MessagingException | UnsupportedEncodingException exception) {
            // Không ghi resetUrl hoặc token vào log để tránh rò rỉ liên kết khôi phục.
            log.warn("Không thể gửi email đặt lại mật khẩu qua SMTP: {}", exception.getClass().getSimpleName());
        }
    }

    private String plainBody(String customerName, String resetUrl, int expiryMinutes) {
        String name = (customerName == null || customerName.isBlank()) ? "Quý khách" : customerName;
        return "Xin chào " + name + ",\n\n"
                + "Bạn vừa yêu cầu đặt lại mật khẩu tài khoản tại Thế Giới Điện Máy.\n"
                + "Vui lòng mở liên kết dưới đây trong vòng " + expiryMinutes + " phút (chỉ dùng 1 lần):\n"
                + resetUrl + "\n\n"
                + "Nếu bạn không thực hiện yêu cầu này, hãy bỏ qua email này — mật khẩu hiện tại của bạn vẫn an toàn.\n"
                + "Hotline hỗ trợ: 1900 0000.\n"
                + "Trân trọng,\nThế Giới Điện Máy";
    }

    private String htmlBody(String customerName, String resetUrl, int expiryMinutes) {
        String safeName = HtmlUtils.htmlEscape((customerName == null || customerName.isBlank()) ? "Quý khách" : customerName);
        String safeUrl = HtmlUtils.htmlEscape(resetUrl);
        return """
                <!DOCTYPE html>
                <html lang="vi">
                <body style="margin:0;padding:24px;background:#f4f6fb;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;color:#111827;">
                  <div style="max-width:560px;margin:0 auto;background:#ffffff;border-radius:14px;padding:28px;border:1px solid #e5e7eb;">
                    <h2 style="margin:0 0 12px;color:#0b4ea2;font-size:20px;">Đặt lại mật khẩu tài khoản</h2>
                    <p style="margin:0 0 14px;line-height:1.6;">Xin chào <strong>%s</strong>,</p>
                    <p style="margin:0 0 18px;line-height:1.6;">
                      Chúng tôi nhận được yêu cầu đặt lại mật khẩu cho tài khoản Thế Giới Điện Máy của bạn.
                      Nhấn nút bên dưới để tạo mật khẩu mới (liên kết có hiệu lực trong <strong>%d phút</strong> và chỉ dùng 1 lần):
                    </p>
                    <p style="margin:22px 0;text-align:center;">
                      <a href="%s" style="display:inline-block;background:#0b4ea2;color:#ffffff;text-decoration:none;font-weight:600;padding:12px 24px;border-radius:10px;">
                        Đặt lại mật khẩu
                      </a>
                    </p>
                    <p style="margin:0 0 12px;font-size:13px;color:#4b5563;line-height:1.6;">
                      Nếu nút không bấm được, hãy sao chép liên kết sau dán vào trình duyệt:<br>
                      <a href="%s" style="color:#0b4ea2;word-break:break-all;">%s</a>
                    </p>
                    <hr style="border:none;border-top:1px solid #e5e7eb;margin:20px 0;">
                    <p style="margin:0;font-size:12px;color:#6b7280;line-height:1.6;">
                      Nếu bạn không yêu cầu đặt lại mật khẩu, vui lòng bỏ qua email này. Cần hỗ trợ vui lòng gọi <strong>1900 0000</strong>.
                    </p>
                  </div>
                </body>
                </html>
                """.formatted(safeName, expiryMinutes, safeUrl, safeUrl, safeUrl);
    }
}
