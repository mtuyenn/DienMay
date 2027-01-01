package com.dienmay.marketing.dto;

import com.dienmay.marketing.entity.CampaignPlacement;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ActiveDealView(
        Long campaignId,
        String campaignName,
        CampaignPlacement placement,
        Long productId,
        BigDecimal listPrice,
        BigDecimal salePrice,
        int discountPercent,
        int quotaLimit,
        int usedCount,
        int remainingQuota,
        LocalDateTime startsAt,
        LocalDateTime endsAt
) {
    public int remainingPercent() {
        if (quotaLimit <= 0) return 0;
        return Math.max(8, Math.min(100, (int) Math.round(remainingQuota * 100.0 / quotaLimit)));
    }
}
