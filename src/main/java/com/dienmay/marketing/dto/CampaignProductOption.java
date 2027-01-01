package com.dienmay.marketing.dto;

import java.math.BigDecimal;

public record CampaignProductOption(
        Long id,
        String sku,
        String name,
        BigDecimal listPrice,
        Long categoryId,
        String categoryName
) {
    public CampaignProductOption(Long id, String sku, String name, BigDecimal listPrice) {
        this(id, sku, name, listPrice, null, "Khác");
    }
}
