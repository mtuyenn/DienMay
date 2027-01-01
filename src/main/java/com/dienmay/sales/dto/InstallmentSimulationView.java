package com.dienmay.sales.dto;

import java.math.BigDecimal;

public record InstallmentSimulationView(
        Long planId,
        String code,
        String name,
        String providerName,
        int termMonths,
        BigDecimal monthlyInterestRate,
        BigDecimal minDownPayment,
        BigDecimal financedAmount,
        BigDecimal totalInterest,
        BigDecimal totalPayable,
        BigDecimal monthlyAmount
) {}
