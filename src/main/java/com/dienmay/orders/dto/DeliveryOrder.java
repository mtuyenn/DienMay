package com.dienmay.orders.dto;

import com.dienmay.orders.entity.*;
import java.math.BigDecimal;
import java.util.List;

public record DeliveryOrder(Long id,String code,OrderStatus status,Long version,String branchName,String pickupAddress,
        String receiverName,String receiverPhone,String deliveryAddress,String note,OrderPaymentMethod paymentMethod,
        BigDecimal totalAmount,String trackingCode,boolean claimed,List<Line> items){
    public record Line(String name,int quantity) { }
}
