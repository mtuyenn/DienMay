package com.dienmay.common;

public final class VietnamesePhone {
    private VietnamesePhone() {}

    public static String normalize(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String number = raw.strip();
        return number.startsWith("+84") ? "0" + number.substring(3) : number;
    }

    public static boolean isMobile(String number) {
        return number != null && number.matches("0[35789][0-9]{8}");
    }
}
