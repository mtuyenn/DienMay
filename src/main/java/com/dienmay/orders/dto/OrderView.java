package com.dienmay.orders.dto;

import com.dienmay.orders.entity.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

// Chỉ gắn danh sách Serial đã bàn giao khi đơn ở trạng thái COMPLETED; tuyệt đối không chứa giá vốn.
public record OrderView(Long id, String code, OrderStatus status, String branchName, DeliveryType deliveryType,
                        OrderPaymentMethod paymentMethod, String receiverName, String receiverPhone, String deliveryAddress,
                        String note, String voucherCode, BigDecimal subtotal, BigDecimal discountAmount, BigDecimal totalAmount,
                        LocalDateTime expiresAt, LocalDateTime createdAt,
                        String cancelledReason, String paymentStatus, BigDecimal paidAmount,
                        String shippingCarrier, String trackingCode, LocalDateTime shippedAt,
                        List<Line> items, List<Event> history) {
    public OrderView(Long id, String code, OrderStatus status, String branchName, DeliveryType deliveryType,
                     OrderPaymentMethod paymentMethod, String receiverName, String receiverPhone, String deliveryAddress,
                     String note, String voucherCode, BigDecimal subtotal, BigDecimal discountAmount, BigDecimal totalAmount,
                     LocalDateTime expiresAt, LocalDateTime createdAt,
                     String cancelledReason, String paymentStatus, BigDecimal paidAmount, List<Line> items, List<Event> history) {
        this(id, code, status, branchName, deliveryType, paymentMethod, receiverName, receiverPhone, deliveryAddress,
                note, voucherCode, subtotal, discountAmount, totalAmount, expiresAt, createdAt,
                cancelledReason, paymentStatus, paidAmount, null, null, null, items, history);
    }
    public OrderView(Long id, String code, OrderStatus status, String branchName, DeliveryType deliveryType,
                     OrderPaymentMethod paymentMethod, String receiverName, String receiverPhone, String deliveryAddress,
                     String note, BigDecimal subtotal, BigDecimal totalAmount, LocalDateTime expiresAt, LocalDateTime createdAt,
                     String cancelledReason, String paymentStatus, BigDecimal paidAmount, List<Line> items, List<Event> history) {
        this(id, code, status, branchName, deliveryType, paymentMethod, receiverName, receiverPhone, deliveryAddress,
                note, null, subtotal, BigDecimal.ZERO, totalAmount, expiresAt, createdAt,
                cancelledReason, paymentStatus, paidAmount, null, null, null, items, history);
    }
    public record Line(String name, int quantity, BigDecimal unitPrice, BigDecimal lineTotal, List<String> serials) {
        public Line(String name, int quantity, BigDecimal unitPrice, BigDecimal lineTotal) {
            this(name, quantity, unitPrice, lineTotal, List.of());
        }
    }
    public record Event(OrderStatus fromStatus, OrderStatus toStatus, String actor, String note, LocalDateTime changedAt) {}
}
