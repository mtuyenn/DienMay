package com.dienmay.customer.reset;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.customer.password-reset")
public class PasswordResetProperties {
    private String publicBaseUrl = "http://localhost:8081";
    private String fromAddress = "no-reply@thegioidienmay.vn";
    private String fromName = "Thế Giới Điện Máy";
    private int expiryMinutes = 15;
    private int maxRequestsPerWindow = 3;
    private int windowMinutes = 15;
    private int maxRateEntries = 50000;

    public String getPublicBaseUrl() { return publicBaseUrl; }
    public void setPublicBaseUrl(String publicBaseUrl) { this.publicBaseUrl = publicBaseUrl; }
    public String getFromAddress() { return fromAddress; }
    public void setFromAddress(String fromAddress) { this.fromAddress = fromAddress; }
    public String getFromName() { return fromName; }
    public void setFromName(String fromName) { this.fromName = fromName; }
    public int getExpiryMinutes() { return expiryMinutes; }
    public void setExpiryMinutes(int expiryMinutes) { this.expiryMinutes = expiryMinutes; }
    public int getMaxRequestsPerWindow() { return maxRequestsPerWindow; }
    public void setMaxRequestsPerWindow(int maxRequestsPerWindow) { this.maxRequestsPerWindow = maxRequestsPerWindow; }
    public int getWindowMinutes() { return windowMinutes; }
    public void setWindowMinutes(int windowMinutes) { this.windowMinutes = windowMinutes; }
    public int getMaxRateEntries() { return maxRateEntries; }
    public void setMaxRateEntries(int maxRateEntries) { this.maxRateEntries = maxRateEntries; }
}
