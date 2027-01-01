package com.dienmay.sales;

import com.dienmay.common.exception.BusinessException;
import com.dienmay.sales.service.InstallmentCalculator;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InstallmentCalculatorTest {

    @Test
    void installmentCalculator_indivisibleZeroPercentPlan_absorbsRemainderOnLastInstallment() {
        var calc = InstallmentCalculator.calculate(
                new BigDecimal("10000000"), BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, 3);
        assertThat(calc.financed()).isEqualByComparingTo("10000000");
        assertThat(calc.totalInterest()).isEqualByComparingTo("0");
        assertThat(calc.totalPayable()).isEqualByComparingTo("10000000");
        assertThat(calc.scheduleAmounts()).containsExactly(
                new BigDecimal("3333333.00"),
                new BigDecimal("3333333.00"),
                new BigDecimal("3333334.00"));
        BigDecimal sum = calc.scheduleAmounts().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(sum).isEqualByComparingTo(calc.totalPayable());
    }

    @Test
    void installmentCalculator_downPaymentBelowMinimum_throwsBusinessException() {
        assertThatThrownBy(() -> InstallmentCalculator.calculate(
                new BigDecimal("10000000"), new BigDecimal("1000000"), new BigDecimal("20"), BigDecimal.ZERO, 6))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("tối thiểu");
    }

    @Test
    void installmentCalculator_financedLessThanTermMonths_throwsBusinessException() {
        assertThatThrownBy(() -> InstallmentCalculator.calculate(
                new BigDecimal("3000000"), new BigDecimal("2999999"), BigDecimal.ZERO, BigDecimal.ZERO, 3))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("số kỳ hạn");
    }

}
