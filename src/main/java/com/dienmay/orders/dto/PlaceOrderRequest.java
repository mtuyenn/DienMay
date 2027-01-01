package com.dienmay.orders.dto;

import com.dienmay.orders.entity.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

// Không có giá/Serial/customerId do trình duyệt quyết định; service tự tính và chọn hàng.
// expectedUnitPrices chỉ dùng để phát hiện giá Flash Sale vừa tăng so với lúc khách xem để yêu cầu xác nhận lại.
public record PlaceOrderRequest(
        @NotBlank String placeToken,
        @NotNull @Positive Long branchId,
        @NotNull DeliveryType deliveryType,
        @NotNull OrderPaymentMethod paymentMethod,
        @NotBlank @Size(max=100) String receiverName,
        @NotBlank @Size(max=20) String receiverPhone,
        @Size(max=255) String deliveryAddress,
        @Size(max=255) String note,
        @NotEmpty @Size(max=30) List<@Valid OrderLineRequest> items,
        @Size(max=40) String voucherCode,
        Map<Long, BigDecimal> expectedUnitPrices) {
    public PlaceOrderRequest(String placeToken, Long branchId, DeliveryType deliveryType, OrderPaymentMethod paymentMethod,
                             String receiverName, String receiverPhone, String deliveryAddress, String note,
                             List<OrderLineRequest> items) {
        this(placeToken, branchId, deliveryType, paymentMethod, receiverName, receiverPhone, deliveryAddress, note, items, null, Map.of());
    }
    public PlaceOrderRequest(String placeToken, Long branchId, DeliveryType deliveryType, OrderPaymentMethod paymentMethod,
                             String receiverName, String receiverPhone, String deliveryAddress, String note,
                             List<OrderLineRequest> items, String voucherCode) {
        this(placeToken, branchId, deliveryType, paymentMethod, receiverName, receiverPhone, deliveryAddress, note, items, voucherCode, Map.of());
    }
}
