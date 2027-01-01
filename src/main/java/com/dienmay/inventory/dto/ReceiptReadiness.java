package com.dienmay.inventory.dto;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Điều kiện giao nhận dùng chung cho màn hình chi tiết và giao dịch hoàn tất. */
public record ReceiptReadiness(boolean hasAttachment, boolean delivererSigned, boolean receiverSigned) {
    public static ReceiptReadiness of(long attachmentCount, Collection<String> activeRoles) {
        return new ReceiptReadiness(attachmentCount > 0, activeRoles.contains("DELIVERER"), activeRoles.contains("RECEIVER"));
    }

    public boolean ready() {
        return hasAttachment && delivererSigned && receiverSigned;
    }

    public List<String> missing() {
        List<String> missing = new ArrayList<>();
        if (!hasAttachment) missing.add("ảnh giao nhận hoặc chứng từ NCC");
        if (!delivererSigned) missing.add("chữ ký bên giao");
        if (!receiverSigned) missing.add("chữ ký bên nhận");
        return missing;
    }
}
