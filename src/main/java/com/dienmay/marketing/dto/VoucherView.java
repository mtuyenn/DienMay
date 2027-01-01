package com.dienmay.marketing.dto;

import com.dienmay.marketing.entity.ApprovalStatus;
import com.dienmay.marketing.entity.DiscountType;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record VoucherView(
        Long id,
        String code,
        String name,
        String description,
        DiscountType discountType,
        BigDecimal discountValue,
        BigDecimal maxDiscountAmount,
        BigDecimal minOrderAmount,
        int usageLimit,
        int usedCount,
        LocalDateTime startsAt,
        LocalDateTime endsAt,
        ApprovalStatus status,
        String createdByName,
        String approvedByName,
        LocalDateTime approvedAt,
        String rejectionReason,
        boolean liveNow
) {}
