package com.dienmay.inventory.dto;

import java.time.LocalDateTime;

public record ReceiptSummary(Long id, String code, String supplierName, Long branchId, String branchName,
                             String createdByName, LocalDateTime createdAt, String status, Long version) {
    public ReceiptSummary(Long id, String code, String supplierName, Long branchId, String branchName,
                          String createdByName, LocalDateTime createdAt) {
        this(id, code, supplierName, branchId, branchName, createdByName, createdAt, "COMPLETED", 0L);
    }
}
