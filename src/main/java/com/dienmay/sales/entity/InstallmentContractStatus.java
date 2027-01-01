package com.dienmay.sales.entity;

public enum InstallmentContractStatus {
    PENDING_APPROVAL,
    ACTIVE,
    PAID_OFF,
    REJECTED,
    CANCELLED;

    public String getLabel() {
        return switch (this) {
            case PENDING_APPROVAL -> "Chờ duyệt";
            case ACTIVE -> "Đang trả góp";
            case PAID_OFF -> "Đã tất toán";
            case REJECTED -> "Đã từ chối";
            case CANCELLED -> "Đã hủy";
        };
    }
}
