package com.dienmay.customer;

import com.dienmay.common.exception.BusinessException;
import com.dienmay.orders.dto.PlaceOrderRequest;
import com.dienmay.orders.entity.*;
import com.dienmay.orders.service.GuestOrderPlacementService;
import com.dienmay.support.MySqlIntegrationTestBase;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.assertj.core.api.Assertions.*;

class GuestCheckoutAtomicityIT extends MySqlIntegrationTestBase {
    @Autowired GuestOrderPlacementService checkout;
    @Autowired JdbcTemplate jdbc;
    @Test void place_invalidOrder_rollsBackGuestIdentitySoPhoneCanRetry(){
        String phone="09"+String.format("%08d",Math.floorMod(UUID.randomUUID().getMostSignificantBits(),100000000));
        var request=new PlaceOrderRequest(UUID.randomUUID().toString(),null,DeliveryType.PICKUP,OrderPaymentMethod.PAY_AT_STORE,"Khách guest",phone,null,null,List.of());
        try{
            assertThatThrownBy(()->checkout.place(request,null)).isInstanceOf(BusinessException.class);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM customer WHERE phone=?",Long.class,phone)).isZero();
        }finally{
            // Testcontainers-only safety cleanup if a future regression commits the failed guest.
            jdbc.update("DELETE FROM customer WHERE phone=?",phone);
        }
    }
}
