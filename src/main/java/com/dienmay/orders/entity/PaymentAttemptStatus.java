package com.dienmay.orders.entity;

public enum PaymentAttemptStatus {
    INITIATED,
    SUCCEEDED,
    FAILED,
    EXPIRED,
    LATE_PAID_REVIEW,
    DUPLICATE_PAID_REVIEW,
    RESOLVED;

    public boolean isTerminal() {
        return this != INITIATED;
    }
}
