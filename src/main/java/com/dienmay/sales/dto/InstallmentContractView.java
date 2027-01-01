package com.dienmay.sales.dto;

import com.dienmay.sales.entity.InstallmentContractStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record InstallmentContractView(
        Long id,
        String contractCode,
        Long branchId,
        String branchName,
        String planName,
        String providerName,
        String customerName,
        String customerPhone,
        String idCardLast4,
        BigDecimal principalAmount,
        BigDecimal downPaymentAmount,
        BigDecimal financedAmount,
        BigDecimal totalInterest,
        BigDecimal totalPayable,
        BigDecimal paidAmount,
        BigDecimal remainingAmount,
        int termMonths,
        BigDecimal monthlyAmount,
        InstallmentContractStatus status,
        String note,
        LocalDateTime createdAt,
        LocalDateTime approvedAt,
        List<InstallmentScheduleView> schedules
) {}
