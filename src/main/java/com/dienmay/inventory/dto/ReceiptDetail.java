package com.dienmay.inventory.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record ReceiptDetail(ReceiptSummary receipt, String note, List<ReceiptItemView> items, BigDecimal total,
                            String contentHash, LocalDateTime completedAt, String completedByName,
                            LocalDateTime cancelledAt, String cancelledByName, String cancelReason,
                            List<ReceiptAuditView> auditLogs) {
    public ReceiptDetail(ReceiptSummary receipt, String note, List<ReceiptItemView> items, BigDecimal total) {
        this(receipt, note, items, total, null, null, null, null, null, null, List.of());
    }
}
