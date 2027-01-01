package com.dienmay.sales.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Tính toán lịch trả góp nguyên đồng VND: kỳ cuối hấp thụ phần dư làm tròn để SUM(kỳ) == totalPayable chính xác tuyệt đối.
 */
public final class InstallmentCalculator {
    public record PlanBreakdown(
            BigDecimal principal,
            BigDecimal downPayment,
            BigDecimal financed,
            BigDecimal totalInterest,
            BigDecimal totalPayable,
            BigDecimal monthlyAmount,
            List<BigDecimal> scheduleAmounts
    ) {}

    private InstallmentCalculator() {}

    public static PlanBreakdown calculate(BigDecimal principal, BigDecimal downPaymentOverride,
                                          BigDecimal minDownPercent, BigDecimal monthlyRatePercent, int termMonths) {
        BigDecimal cleanPrincipal = InvoiceWriter.money(principal, "Giá trị trả góp");
        BigDecimal minDown = cleanPrincipal.multiply(minDownPercent)
                .divide(new BigDecimal("100"), 0, RoundingMode.HALF_UP)
                .setScale(2);
        BigDecimal down = downPaymentOverride != null
                ? InvoiceWriter.money(downPaymentOverride, "Số tiền trả trước")
                : minDown;
        if (down.compareTo(minDown) < 0) {
            throw new com.dienmay.common.exception.BusinessException("Số tiền trả trước tối thiểu là " + minDown.toBigInteger() + " đ.");
        }
        if (down.compareTo(cleanPrincipal) >= 0) {
            throw new com.dienmay.common.exception.BusinessException("Số tiền trả trước phải nhỏ hơn giá trị sản phẩm.");
        }
        BigDecimal financed = cleanPrincipal.subtract(down).setScale(2);
        if (financed.compareTo(BigDecimal.valueOf(termMonths)) < 0) {
            throw new com.dienmay.common.exception.BusinessException(
                    "Số tiền tài trợ trả góp tối thiểu phải bằng số kỳ hạn (" + termMonths + " đ).");
        }
        BigDecimal totalInterest = financed.multiply(monthlyRatePercent)
                .multiply(BigDecimal.valueOf(termMonths))
                .divide(new BigDecimal("100"), 0, RoundingMode.HALF_UP)
                .setScale(2);
        BigDecimal totalPayable = financed.add(totalInterest).setScale(2);

        BigDecimal baseMonthly = totalPayable.divide(BigDecimal.valueOf(termMonths), 0, RoundingMode.FLOOR).setScale(2);
        List<BigDecimal> installments = new ArrayList<>(termMonths);
        BigDecimal running = BigDecimal.ZERO.setScale(2);
        for (int i = 1; i < termMonths; i++) {
            installments.add(baseMonthly);
            running = running.add(baseMonthly);
        }
        BigDecimal lastInstallment = totalPayable.subtract(running).setScale(2);
        installments.add(lastInstallment);
        return new PlanBreakdown(cleanPrincipal, down, financed, totalInterest, totalPayable, baseMonthly, installments);
    }
}
