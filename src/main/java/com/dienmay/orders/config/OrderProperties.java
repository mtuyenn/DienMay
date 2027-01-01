package com.dienmay.orders.config;

import jakarta.validation.constraints.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Component @Validated @ConfigurationProperties(prefix="app.order")
public class OrderProperties {
    @Min(1) @Max(1440) private int holdMinutes=15;
    @Min(1) @Max(8760) private int placedHoldHours=24;
    private volatile boolean expiryEnabled=true;
    private volatile boolean simulatedOnlinePaymentEnabled=true;
    private volatile OnlinePaymentMode onlinePaymentMode;
    private final Vnpay vnpay = new Vnpay();
    private final boolean prodProfileActive;

    public OrderProperties() {
        this.prodProfileActive = false;
    }

    @Autowired
    public OrderProperties(Environment environment) {
        this.prodProfileActive = environment != null && environment.acceptsProfiles(Profiles.of("prod"));
    }

    public int getHoldMinutes(){return holdMinutes;}
    public void setHoldMinutes(int value){holdMinutes=value;}
    public int getPlacedHoldHours(){return placedHoldHours;}
    public void setPlacedHoldHours(int value){placedHoldHours=value;}
    public boolean isExpiryEnabled(){return expiryEnabled;}
    public void setExpiryEnabled(boolean value){expiryEnabled=value;}

    public OnlinePaymentMode getOnlinePaymentMode() { return onlinePaymentMode; }
    public void setOnlinePaymentMode(OnlinePaymentMode value) { this.onlinePaymentMode = value; }
    public Vnpay getVnpay() { return vnpay; }

    public OnlinePaymentMode effectiveOnlinePaymentMode() {
        if (onlinePaymentMode == OnlinePaymentMode.VNPAY_SANDBOX) {
            return OnlinePaymentMode.VNPAY_SANDBOX;
        }
        if (prodProfileActive || !simulatedOnlinePaymentEnabled || onlinePaymentMode == OnlinePaymentMode.DISABLED) {
            return OnlinePaymentMode.DISABLED;
        }
        return OnlinePaymentMode.SIMULATED;
    }

    public boolean isSimulatedOnlinePaymentEnabled() {
        return effectiveOnlinePaymentMode() == OnlinePaymentMode.SIMULATED;
    }

    public void setSimulatedOnlinePaymentEnabled(boolean value) {
        this.simulatedOnlinePaymentEnabled = value;
    }

    public boolean isVnpaySandboxMode() {
        return effectiveOnlinePaymentMode() == OnlinePaymentMode.VNPAY_SANDBOX;
    }

    /** Cho phép đặt mới đơn ONLINE trên checkout (khác với tiếp nhận IPN cho giao dịch đã phát sinh). */
    public boolean isOnlineCheckoutAvailable() {
        OnlinePaymentMode mode = effectiveOnlinePaymentMode();
        if (mode == OnlinePaymentMode.SIMULATED) return true;
        if (mode == OnlinePaymentMode.VNPAY_SANDBOX) return vnpay.isConfigured() && vnpay.isAcceptNewAttempts();
        return false;
    }

    public static class Vnpay {
        private volatile String tmnCode = "";
        private volatile String hashSecret = "";
        private volatile String returnUrl = "http://127.0.0.1:8081/checkout/pay/vnpay/return";
        private volatile boolean acceptNewAttempts = true;
        private volatile boolean confirmOnReturn = false;

        public String getTmnCode() { return tmnCode; }
        public void setTmnCode(String value) { this.tmnCode = value == null ? "" : value.strip(); }
        public String getHashSecret() { return hashSecret; }
        public void setHashSecret(String value) { this.hashSecret = value == null ? "" : value.strip(); }
        public String getReturnUrl() { return returnUrl; }
        public void setReturnUrl(String value) { this.returnUrl = value == null ? "" : value.strip(); }
        public boolean isAcceptNewAttempts() { return acceptNewAttempts; }
        public void setAcceptNewAttempts(boolean value) { this.acceptNewAttempts = value; }
        public boolean isConfirmOnReturn() { return confirmOnReturn; }
        public void setConfirmOnReturn(boolean value) { this.confirmOnReturn = value; }

        public boolean isConfigured() {
            return tmnCode != null && !tmnCode.isBlank()
                    && hashSecret != null && !hashSecret.isBlank()
                    && returnUrl != null && (returnUrl.startsWith("http://") || returnUrl.startsWith("https://"));
        }
    }
}
