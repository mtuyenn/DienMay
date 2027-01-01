package com.dienmay.marketing.dto;

import java.math.BigDecimal;

public record VoucherPreview(
        boolean valid,
        String code,
        BigDecimal discountAmount,
        BigDecimal finalTotal,
        String message
) {}
