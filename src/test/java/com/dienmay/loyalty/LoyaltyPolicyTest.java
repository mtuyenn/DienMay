package com.dienmay.loyalty;

import com.dienmay.loyalty.service.LoyaltyService;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.assertj.core.api.Assertions.*;

class LoyaltyPolicyTest {
    @Test void points_areWholePointsForEveryThousandDong(){
        assertThat(LoyaltyService.pointsFor(new BigDecimal("10000000"))).isEqualTo(10000);
        assertThat(LoyaltyService.pointsFor(new BigDecimal("1499999"))).isEqualTo(1499);
        assertThat(LoyaltyService.pointsFor(new BigDecimal("999"))).isZero();
        assertThat(LoyaltyService.pointsFor(BigDecimal.ZERO)).isZero();
    }
    @Test void points_neverAcceptNegativeOrMissingMoney(){
        assertThatThrownBy(()->LoyaltyService.pointsFor(new BigDecimal("-1"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(()->LoyaltyService.pointsFor(null)).isInstanceOf(IllegalArgumentException.class);
    }
}
