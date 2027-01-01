package com.dienmay.orders.dto;

import java.math.BigDecimal;

public record VnpayReturnView(
        boolean signatureValid,
        String orderCode,
        String txnRef,
        String uiState,
        String message,
        BigDecimal amount
) {}
