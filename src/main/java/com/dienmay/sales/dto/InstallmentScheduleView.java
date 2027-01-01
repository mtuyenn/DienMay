package com.dienmay.sales.dto;

import com.dienmay.sales.entity.InstallmentScheduleStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record InstallmentScheduleView(
        Long id,
        int installmentNo,
        LocalDate dueDate,
        BigDecimal dueAmount,
        BigDecimal paidAmount,
        InstallmentScheduleStatus status,
        String paymentMethod,
        String paymentRef,
        LocalDateTime paidAt
) {}
