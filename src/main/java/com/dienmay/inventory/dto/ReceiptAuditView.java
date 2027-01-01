package com.dienmay.inventory.dto;

import java.time.LocalDateTime;

public record ReceiptAuditView(String action, String previousStatus, String newStatus,
                               long receiptVersion, String actorName, String summary, LocalDateTime createdAt) {}
