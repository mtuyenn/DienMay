package com.dienmay.marketing.dto;

import com.dienmay.marketing.entity.ApprovalStatus;
import com.dienmay.marketing.entity.CampaignPlacement;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CampaignView(
        Long id,
        String code,
        String name,
        CampaignPlacement placement,
        Long productId,
        String productSku,
        String productName,
        BigDecimal listPrice,
        BigDecimal salePrice,
        BigDecimal referenceCost,
        boolean belowCost,
        BigDecimal estimatedMargin,
        int quotaLimit,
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
