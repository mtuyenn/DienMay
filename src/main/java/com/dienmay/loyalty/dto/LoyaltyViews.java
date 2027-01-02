package com.dienmay.loyalty.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class LoyaltyViews {
    private LoyaltyViews() { }
    public record Reward(long id,String name,String description,String icon,long pointsCost,
                         BigDecimal referenceValue,int stock,boolean active,String requestToken,String imageUrl,VoucherOffer voucher) {
        public Reward(long id,String name,String description,String icon,long pointsCost,BigDecimal referenceValue,int stock,boolean active,String requestToken,String imageUrl){this(id,name,description,icon,pointsCost,referenceValue,stock,active,requestToken,imageUrl,null);}
        public Reward(long id,String name,String description,String icon,long pointsCost,BigDecimal referenceValue,int stock,boolean active,String requestToken){
            this(id,name,description,icon,pointsCost,referenceValue,stock,active,requestToken,null);
        }
        public boolean isVoucher(){return voucher!=null;}
    }
    public record VoucherOffer(int percent,BigDecimal minOrder,BigDecimal maxDiscount,int validDays){
        public String conditions(){return "Giảm "+percent+"% · Đơn từ "+money(minOrder)+"đ · Tối đa "+money(maxDiscount)+"đ · Hạn "+validDays+" ngày · Chỉ 1 mã/đơn";}
    }
    public static String money(BigDecimal value){return java.text.NumberFormat.getIntegerInstance(java.util.Locale.forLanguageTag("vi-VN")).format(value);}
    public record RedemptionCheckout(Reward reward,long balance,RewardDeliveryForm deliveryForm) { }
    public record Entry(long id,long points,String description,LocalDateTime createdAt) { }
    public record Redemption(long id,long customerId,String customerName,String phone,long rewardId,
                             String rewardName,long pointsCost,String status,LocalDateTime createdAt,
                             String deliveryMethod,String receiverName,String receiverPhone,String deliveryAddress,
                             String shippingCarrier,String trackingCode,LocalDateTime shippedAt,LocalDateTime deliveredAt,BigDecimal shippingFee) {
        public Redemption(long id,long customerId,String customerName,String phone,long rewardId,String rewardName,long pointsCost,String status,LocalDateTime createdAt){
            this(id,customerId,customerName,phone,rewardId,rewardName,pointsCost,status,createdAt,"PICKUP",null,null,null,null,null,null,null,BigDecimal.ZERO);
        }
        public String statusLabel(){if("VOUCHER".equals(deliveryMethod))return "Đã cấp voucher";return switch(status){
            case "FULFILLED"->"Đã nhận quà";case "CANCELLED"->"Đã hủy, hoàn điểm";case "SHIPPING"->"Đang giao quà";
            default->"DELIVERY".equals(deliveryMethod)?"Chờ giao quà":"Chờ nhận tại cửa hàng";
        };}
        public String deliveryLabel(){return "VOUCHER".equals(deliveryMethod)?"Voucher trong tài khoản":("DELIVERY".equals(deliveryMethod)?"Giao tận nơi":"Nhận tại cửa hàng");}
        public boolean canCancel(){return "PENDING".equals(status);}
        public boolean canConfirmReceipt(){return "DELIVERY".equals(deliveryMethod)&&"SHIPPING".equals(status);}
    }
    public record Account(long balance,List<Reward> rewards,List<Entry> history,List<Redemption> redemptions) {
        public long available(){return Math.max(0,balance);}
        public long debt(){return balance<0?-balance:0;}
    }
}
