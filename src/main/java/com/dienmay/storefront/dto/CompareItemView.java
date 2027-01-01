package com.dienmay.storefront.dto;

import java.math.BigDecimal;

public record CompareItemView(
        Long id,
        String name,
        String brandName,
        String categoryName,
        String imageUrl,
        BigDecimal listPrice,
        BigDecimal effectivePrice,
        Integer discountPercent,
        int warrantyMonths,
        int inStockBranches,
        int totalBranches,
        BigDecimal minMonthlyInstallment
) {}
