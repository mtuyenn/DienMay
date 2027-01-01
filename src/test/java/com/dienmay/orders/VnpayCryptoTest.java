package com.dienmay.orders;

import com.dienmay.orders.config.OnlinePaymentMode;
import com.dienmay.orders.config.OrderProperties;
import com.dienmay.orders.service.VnpayCrypto;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import static org.assertj.core.api.Assertions.assertThat;

class VnpayCryptoTest {

    @Test
    void vnpayCrypto_officialV210Parameters_signsAndVerifiesDeterministically() {
        String secret = "SANDBOXTESTSECRETKEY2026VNPAY210";
        Map<String, String> params = new LinkedHashMap<>();
        params.put("vnp_Version", "2.1.0");
        params.put("vnp_Command", "pay");
        params.put("vnp_TmnCode", "DEMOTMN1");
        params.put("vnp_Amount", VnpayCrypto.toVnpayAmount(new BigDecimal("9500000.00")));
        params.put("vnp_CurrCode", "VND");
        params.put("vnp_TxnRef", "DH2026122200001TABCDEF12");
        params.put("vnp_OrderInfo", "Thanh toan don hang DH-20261222-00001");
        params.put("vnp_OrderType", "other");
        params.put("vnp_Locale", "vn");
        params.put("vnp_ReturnUrl", "http://localhost:8081/checkout/pay/vnpay/return");
        params.put("vnp_IpAddr", "127.0.0.1");
        params.put("vnp_CreateDate", "20261222120000");
        params.put("vnp_ExpireDate", "20261222121500");

        String canonical = VnpayCrypto.canonicalQuery(params);
        assertThat(canonical).startsWith("vnp_Amount=950000000&vnp_Command=pay&vnp_CreateDate=20261222120000");
        assertThat(canonical).contains("vnp_OrderInfo=Thanh+toan+don+hang+DH-20261222-00001");

        String url = VnpayCrypto.buildSignedPayUrl("https://sandbox.vnpayment.vn/paymentv2/vpcpay.html", params, secret);
        assertThat(url).startsWith("https://sandbox.vnpayment.vn/paymentv2/vpcpay.html?");
        String hash = url.substring(url.indexOf("vnp_SecureHash=") + "vnp_SecureHash=".length());
        assertThat(hash).hasSize(128).matches("[0-9a-f]{128}");

        Map<String, String> callback = new LinkedHashMap<>(params);
        callback.put("vnp_SecureHash", hash);
        callback.put("vnp_SecureHashType", "HMACSHA512");
        assertThat(VnpayCrypto.verifySignature(callback, secret)).isTrue();

        // Sửa 1 ký tự số tiền hoặc khóa sai -> fail
        Map<String, String> tampered = new LinkedHashMap<>(callback);
        tampered.put("vnp_Amount", "950000100");
        assertThat(VnpayCrypto.verifySignature(tampered, secret)).isFalse();
        assertThat(VnpayCrypto.verifySignature(callback, "WRONGSECRET")).isFalse();
    }

    @Test
    void vnpayCrypto_amountConversion_handlesVndAndRejectsInvalidMinorUnits() {
        assertThat(VnpayCrypto.toVnpayAmount(new BigDecimal("10000000"))).isEqualTo("1000000000");
        assertThat(VnpayCrypto.parseVnpayAmount("950000000")).contains(new BigDecimal("9500000.00"));
        assertThat(VnpayCrypto.parseVnpayAmount("0")).isEmpty();
        assertThat(VnpayCrypto.parseVnpayAmount("-100")).isEmpty();
        assertThat(VnpayCrypto.parseVnpayAmount("abc")).isEmpty();
    }

    @Test
    void orderProperties_threePaymentModes_neverFallbackToSimulatedAndHonorAcceptNewAttempts() {
        OrderProperties missingVnpay = new OrderProperties();
        missingVnpay.setOnlinePaymentMode(OnlinePaymentMode.VNPAY_SANDBOX);
        assertThat(missingVnpay.effectiveOnlinePaymentMode()).isEqualTo(OnlinePaymentMode.VNPAY_SANDBOX);
        assertThat(missingVnpay.isSimulatedOnlinePaymentEnabled()).isFalse();
        assertThat(missingVnpay.isOnlineCheckoutAvailable()).isFalse();

        missingVnpay.getVnpay().setTmnCode("DEMOTMN1");
        missingVnpay.getVnpay().setHashSecret("TESTSECRET");
        assertThat(missingVnpay.isOnlineCheckoutAvailable()).isTrue();

        // Tạm ngưng giao dịch mới nhưng vẫn giữ mode VNPAY_SANDBOX để nhận IPN cho giao dịch cũ
        missingVnpay.getVnpay().setAcceptNewAttempts(false);
        assertThat(missingVnpay.isVnpaySandboxMode()).isTrue();
        assertThat(missingVnpay.isOnlineCheckoutAvailable()).isFalse();

        // Profile prod không bao giờ cho SIMULATED
        MockEnvironment prodEnv = new MockEnvironment();
        prodEnv.setActiveProfiles("prod");
        OrderProperties prod = new OrderProperties(prodEnv);
        prod.setOnlinePaymentMode(OnlinePaymentMode.SIMULATED);
        prod.setSimulatedOnlinePaymentEnabled(true);
        assertThat(prod.effectiveOnlinePaymentMode()).isEqualTo(OnlinePaymentMode.DISABLED);
        assertThat(prod.isSimulatedOnlinePaymentEnabled()).isFalse();
    }
}
