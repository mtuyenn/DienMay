package com.dienmay.loyalty.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class LoyaltyViews {
    private LoyaltyViews() { }
    public record Reward(long id,String name,String description,String icon,long pointsCost,
                         BigDecimal referenceValue,int stock,boolean active,String requestToken,String imageUrl) {
        public Reward(long id,String name,String description,String icon,long pointsCost,BigDecimal referenceValue,int stock,boolean active,String requestToken){
            this(id,name,description,icon,pointsCost,referenceValue,stock,active,requestToken,null);
        }
    }
    public record RedemptionCheckout(Reward reward,long balance,RewardDeliveryForm deliveryForm) { }
    public record Entry(long id,long points,String description,LocalDateTime createdAt) { }
    public record Redemption(long id,long customerId,String customerName,String phone,long rewardId,
                             String rewardName,long pointsCost,String status,LocalDateTime createdAt,
                             String deliveryMethod,String receiverName,String receiverPhone,String deliveryAddress,
                             String shippingCarrier,String trackingCode,LocalDateTime shippedAt,LocalDateTime deliveredAt,BigDecimal shippingFee) {
        public Redemption(long id,long customerId,String customerName,String phone,long rewardId,String rewardName,long pointsCost,String status,LocalDateTime createdAt){
            this(id,customerId,customerName,phone,rewardId,rewardName,pointsCost,status,createdAt,"PICKUP",null,null,null,null,null,null,null,BigDecimal.ZERO);
        }
        public String statusLabel(){return switch(status){
            case "FULFILLED"->"Đã nhận quà";case "CANCELLED"->"Đã hủy, hoàn điểm";case "SHIPPING"->"Đang giao quà";
            default->"DELIVERY".equals(deliveryMethod)?"Chờ giao quà":"Chờ nhận tại cửa hàng";
        };}
        public String deliveryLabel(){return "DELIVERY".equals(deliveryMethod)?"Giao tận nơi":"Nhận tại cửa hàng";}
        public boolean canCancel(){return "PENDING".equals(status);}
        public boolean canConfirmReceipt(){return "DELIVERY".equals(deliveryMethod)&&"SHIPPING".equals(status);}
    }
    public record Account(long balance,List<Reward> rewards,List<Entry> history,List<Redemption> redemptions) {
        public long available(){return Math.max(0,balance);}
        public long debt(){return balance<0?-balance:0;}
    }
}
