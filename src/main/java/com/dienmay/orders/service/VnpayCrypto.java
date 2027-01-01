package com.dienmay.orders.service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.*;

/**
 * Chuẩn ký và xác minh chữ ký VNPAY API v2.1.0 (HMAC-SHA512, US_ASCII URL encoding).
 * Không log khóa bí mật, chuỗi băm hay URL chứa chữ ký.
 */
public final class VnpayCrypto {
    private static final String HMAC_SHA512 = "HmacSHA512";

    private VnpayCrypto() {}

    public static String hmacSha512(String secretKey, String data) {
        if (secretKey == null || secretKey.isBlank() || data == null) {
            throw new IllegalArgumentException("Missing secret key or data for HMAC-SHA512");
        }
        try {
            Mac mac = Mac.getInstance(HMAC_SHA512);
            mac.init(new SecretKeySpec(secretKey.getBytes(StandardCharsets.UTF_8), HMAC_SHA512));
            byte[] raw = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(raw.length * 2);
            for (byte b : raw) {
                hex.append(String.format(Locale.ROOT, "%02x", b & 0xff));
            }
            return hex.toString();
        } catch (GeneralSecurityException error) {
            throw new IllegalStateException("Cannot compute HMAC-SHA512", error);
        }
    }

    public static String canonicalQuery(Map<String, String> params) {
        TreeMap<String, String> sorted = new TreeMap<>();
        for (var entry : params.entrySet()) {
            String key = entry.getKey();
            String val = entry.getValue();
            if (key == null || val == null || val.isEmpty()) continue;
            if ("vnp_SecureHash".equals(key) || "vnp_SecureHashType".equals(key)) continue;
            sorted.put(key, val);
        }
        StringBuilder sb = new StringBuilder();
        for (var entry : sorted.entrySet()) {
            if (sb.length() > 0) sb.append('&');
            sb.append(URLEncoder.encode(entry.getKey(), StandardCharsets.US_ASCII))
                    .append('=')
                    .append(URLEncoder.encode(entry.getValue(), StandardCharsets.US_ASCII));
        }
        return sb.toString();
    }

    public static String buildSignedPayUrl(String basePayUrl, Map<String, String> params, String hashSecret) {
        String canonical = canonicalQuery(params);
        String secureHash = hmacSha512(hashSecret, canonical);
        return basePayUrl + "?" + canonical + "&vnp_SecureHash=" + secureHash;
    }

    public static boolean verifySignature(Map<String, String> params, String hashSecret) {
        if (params == null || hashSecret == null || hashSecret.isBlank()) return false;
        String provided = params.get("vnp_SecureHash");
        if (provided == null || provided.isBlank()) return false;
        String canonical = canonicalQuery(params);
        if (canonical.isEmpty()) return false;
        String expected = hmacSha512(hashSecret, canonical);
        return MessageDigest.isEqual(
                expected.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.US_ASCII),
                provided.strip().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.US_ASCII));
    }

    public static String toVnpayAmount(BigDecimal vndAmount) {
        return vndAmount.multiply(BigDecimal.valueOf(100))
                .setScale(0, RoundingMode.UNNECESSARY)
                .toPlainString();
    }

    public static Optional<BigDecimal> parseVnpayAmount(String raw) {
        if (raw == null || !raw.matches("\\d{3,18}")) return Optional.empty();
        try {
            BigDecimal minor = new BigDecimal(raw);
            if (minor.signum() <= 0) return Optional.empty();
            return Optional.of(minor.divide(BigDecimal.valueOf(100), 2, RoundingMode.UNNECESSARY));
        } catch (ArithmeticException | NumberFormatException error) {
            return Optional.empty();
        }
    }
}
