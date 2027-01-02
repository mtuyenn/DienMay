package com.dienmay.loyalty.service;

import com.dienmay.common.exception.BusinessException;
import com.dienmay.common.exception.ResourceNotFoundException;
import com.dienmay.loyalty.dto.LoyaltyViews.*;
import com.dienmay.loyalty.dto.RewardDeliveryForm;
import com.dienmay.common.VietnamesePhone;
import com.dienmay.sales.security.SalesAccess;
import com.dienmay.sales.security.SalesActor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.*;

@Service
@Transactional(readOnly=true)
public class LoyaltyService {
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final SalesAccess access;
    private OwnedVoucherService owned;

    public LoyaltyService(JdbcTemplate jdbc,Clock clock,SalesAccess access){this.jdbc=jdbc;this.clock=clock;this.access=access;}
    @org.springframework.beans.factory.annotation.Autowired
    public LoyaltyService(JdbcTemplate jdbc,Clock clock,SalesAccess access,OwnedVoucherService owned){this(jdbc,clock,access);this.owned=owned;}

    public static long pointsFor(BigDecimal amount){
        if(amount==null||amount.signum()<0)throw new IllegalArgumentException("Số tiền tích điểm không hợp lệ.");
        return amount.divide(BigDecimal.valueOf(1000),0,RoundingMode.DOWN).longValueExact();
    }

    public Account account(long customerId){
        return new Account(balance(customerId),rewards(false),
                jdbc.query("SELECT id,points,description,created_at FROM loyalty_entry WHERE customer_id=? ORDER BY id DESC LIMIT 50",
                        (rs,n)->new Entry(rs.getLong("id"),rs.getLong("points"),rs.getString("description"),rs.getTimestamp("created_at").toLocalDateTime()),customerId),
                jdbc.query(REDEMPTIONS+" WHERE r.customer_id=? ORDER BY r.id DESC LIMIT 50",REDEMPTION,customerId));
    }

    public long balance(long customerId){
        return jdbc.queryForObject("SELECT COALESCE(SUM(points),0) FROM loyalty_entry WHERE customer_id=?",Long.class,customerId);
    }

    public RedemptionCheckout checkout(long customerId,long rewardId){
        var rewards=jdbc.query("SELECT * FROM loyalty_reward WHERE id=? AND active=true",REWARD,rewardId);
        if(rewards.isEmpty())throw new ResourceNotFoundException("Không tìm thấy quà tặng.");
        var forms=jdbc.query("SELECT full_name,phone,address FROM customer WHERE id=? AND active=true",(rs,n)->{
            var form=new RewardDeliveryForm();form.setDeliveryMethod("DELIVERY");form.setReceiverName(rs.getString("full_name"));
            form.setReceiverPhone(rs.getString("phone"));form.setDeliveryAddress(rs.getString("address"));return form;
        },customerId);
        if(forms.isEmpty())throw new ResourceNotFoundException("Không tìm thấy tài khoản khách.");
        return new RedemptionCheckout(rewards.getFirst(),balance(customerId),forms.getFirst());
    }

    public List<Reward> rewardsForAdmin(SalesActor actor){access.requireAdmin(actor);return rewards(true);}
    public List<OwnedVoucherService.Owned> wallet(long customerId){return owned==null?List.of():owned.wallet(customerId,null);}
    public List<Redemption> redemptionsForAdmin(SalesActor actor){
        access.requireAdmin(actor);
        return jdbc.query(REDEMPTIONS+" ORDER BY r.id DESC LIMIT 100",REDEMPTION);
    }

    // Caller đang hoàn tất đơn. Cùng transaction với xuất hóa đơn; lỗi sau đó rollback cả điểm.
    @Transactional(propagation=Propagation.MANDATORY)
    public void earn(long customerId,long invoiceId,BigDecimal total,String orderCode){
        lockCustomer(customerId);
        if(recorded(customerId,"EARN",invoiceId))return;
        addEntry(customerId,invoiceId,"EARN",invoiceId,pointsFor(total),"Tích điểm đơn "+orderCode);
    }

    // Tính lại trên tổng tiền còn lại để nhiều lần trả lẻ không làm sai phần làm tròn.
    @Transactional(propagation=Propagation.MANDATORY)
    public void refundInvoice(long invoiceId,long returnId,BigDecimal total,BigDecimal cumulativeRefund){
        var owners=jdbc.query("SELECT o.customer_id FROM invoice i JOIN orders o ON o.id=i.order_id WHERE i.id=?",(rs,n)->rs.getLong(1),invoiceId);
        if(!owners.isEmpty())refund(owners.getFirst(),invoiceId,returnId,total,cumulativeRefund);
    }

    @Transactional(propagation=Propagation.MANDATORY)
    public void refund(long customerId,long invoiceId,long returnId,BigDecimal total,BigDecimal cumulativeRefund){
        lockCustomer(customerId);
        if(!recorded(customerId,"EARN",invoiceId)||recorded(customerId,"REFUND",returnId))return;
        long current=jdbc.queryForObject("SELECT COALESCE(SUM(points),0) FROM loyalty_entry WHERE customer_id=? AND invoice_id=? AND kind IN ('EARN','REFUND')",
                Long.class,customerId,invoiceId);
        long target=pointsFor(total.subtract(cumulativeRefund).max(BigDecimal.ZERO));
        long delta=Math.min(0,target-current);
        // Cho phép số dư âm nếu điểm đã đổi quà trước khi trả hàng. Mua sau bù điểm âm trước.
        addEntry(customerId,invoiceId,"REFUND",returnId,delta,"Thu hồi điểm trả hàng #"+returnId);
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public long redeem(long customerId,long rewardId,String token){
        return redeem(customerId,rewardId,token,new RewardDeliveryForm());
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public long redeem(long customerId,long rewardId,String token,RewardDeliveryForm form){
        validateToken(token);
        if(!lockCustomer(customerId))throw new BusinessException("Tài khoản không còn hoạt động.");
        var existing=jdbc.query(REDEMPTIONS+" WHERE r.customer_id=? AND r.request_token=?",REDEMPTION,customerId,token);
        if(!existing.isEmpty()){
            var previous=existing.getFirst();
            Delivery delivery="VOUCHER".equals(previous.deliveryMethod())?new Delivery("VOUCHER",null,null,null):validateDelivery(form);
            if(previous.rewardId()!=rewardId||!Objects.equals(previous.deliveryMethod(),delivery.method())
                    ||!Objects.equals(previous.receiverName(),delivery.name())||!Objects.equals(previous.receiverPhone(),delivery.phone())
                    ||!Objects.equals(previous.deliveryAddress(),delivery.address()))throw new BusinessException("Yêu cầu đổi quà không khớp. Vui lòng tải lại trang để đổi lượt mới.");
            return previous.id();
        }
        var rows=jdbc.query("SELECT * FROM loyalty_reward WHERE id=? FOR UPDATE",REWARD,rewardId);
        if(rows.isEmpty())throw new ResourceNotFoundException("Không tìm thấy quà tặng.");
        Reward reward=rows.getFirst();
        Delivery delivery=reward.isVoucher()?new Delivery("VOUCHER",null,null,null):validateDelivery(form);
        if(form==null)throw new BusinessException("Thiếu thông tin xác nhận đổi quà.");
        if(!reward.active()||reward.stock()<1)throw new BusinessException("Quà này đã hết, vui lòng chọn quà khác.");
        if(form.getExpectedPointsCost()!=null&&form.getExpectedPointsCost()!=reward.pointsCost())
            throw new BusinessException("Điểm đổi quà đã thay đổi. Vui lòng kiểm tra mức điểm mới và xác nhận lại.");
        if(balance(customerId)<reward.pointsCost())throw new BusinessException("Bạn chưa đủ điểm để đổi quà này.");
        jdbc.update("INSERT INTO loyalty_redemption(customer_id,reward_id,request_token,reward_name,points_cost,status,created_at,delivery_method,receiver_name,receiver_phone,delivery_address,shipping_fee) VALUES (?,?,?,?,?,?,?,?,?,?,?,0)",
                customerId,rewardId,token,reward.name(),reward.pointsCost(),reward.isVoucher()?"FULFILLED":"PENDING",now(),delivery.method(),delivery.name(),delivery.phone(),delivery.address());
        long id=jdbc.queryForObject("SELECT id FROM loyalty_redemption WHERE customer_id=? AND request_token=?",Long.class,customerId,token);
        jdbc.update("UPDATE loyalty_reward SET stock=stock-1 WHERE id=?",rewardId);
        if(reward.isVoucher()){
            var offer=reward.voucher();var created=LocalDateTime.now(clock);
            jdbc.update("INSERT INTO loyalty_voucher(code,customer_id,redemption_id,discount_percent,min_order_amount,max_discount_amount,created_at,expires_at) VALUES (?,?,?,?,?,?,?,?)",
                    "LP-"+UUID.randomUUID().toString().replace("-","").toUpperCase(Locale.ROOT),customerId,id,offer.percent(),offer.minOrder(),offer.maxDiscount(),created,created.plusDays(offer.validDays()));
            form.setDeliveryMethod("VOUCHER");
        }
        addEntry(customerId,null,"REDEEM",id,-reward.pointsCost(),"Đổi quà: "+reward.name());
        return id;
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void cancel(long customerId,long redemptionId){cancelInternal(customerId,redemptionId,null);}

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void process(long redemptionId,String action,SalesActor actor){
        var admin=access.requireAdmin(actor);
        var owners=jdbc.query("SELECT customer_id FROM loyalty_redemption WHERE id=?",(rs,n)->rs.getLong(1),redemptionId);
        if(owners.isEmpty())throw new ResourceNotFoundException("Không tìm thấy lượt đổi quà.");
        long owner=owners.getFirst();
        if("cancel".equals(action)){cancelInternal(owner,redemptionId,admin.getId());return;}
        if(!"fulfill".equals(action))throw new BusinessException("Thao tác không hợp lệ.");
        lockCustomer(owner);
        Redemption redemption=lockRedemption(owner,redemptionId);
        if("FULFILLED".equals(redemption.status()))return;
        boolean shipped="DELIVERY".equals(redemption.deliveryMethod())&&"SHIPPING".equals(redemption.status());
        if("DELIVERY".equals(redemption.deliveryMethod())&&!shipped)throw new BusinessException("Quà giao tận nơi phải được bàn giao vận chuyển trước khi xác nhận đã giao.");
        if(!shipped&&!"PENDING".equals(redemption.status()))throw new BusinessException("Lượt đổi quà đã hủy.");
        if(!shipped&&balance(owner)<0)throw new BusinessException("Khách đang thiếu điểm do trả hàng. Hãy hủy lượt đổi để hoàn điểm.");
        jdbc.update("UPDATE loyalty_redemption SET status='FULFILLED',processed_at=?,delivered_at=?,processed_by=? WHERE id=?",now(),now(),admin.getId(),redemptionId);
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void ship(long redemptionId,String carrier,String tracking,SalesActor actor){
        var admin=access.requireAdmin(actor);
        String cleanCarrier=required(carrier,2,60,"Đơn vị vận chuyển"),cleanTracking=required(tracking,2,60,"Mã vận đơn");
        var owners=jdbc.query("SELECT customer_id FROM loyalty_redemption WHERE id=?",(rs,n)->rs.getLong(1),redemptionId);
        if(owners.isEmpty())throw new ResourceNotFoundException("Không tìm thấy lượt đổi quà.");
        long owner=owners.getFirst();lockCustomer(owner);
        Redemption redemption=lockRedemption(owner,redemptionId);
        if(!"DELIVERY".equals(redemption.deliveryMethod()))throw new BusinessException("Lượt đổi này nhận tại cửa hàng, không cần vận chuyển.");
        if("SHIPPING".equals(redemption.status())&&cleanCarrier.equals(redemption.shippingCarrier())&&cleanTracking.equals(redemption.trackingCode()))return;
        if(!"PENDING".equals(redemption.status()))throw new BusinessException("Chỉ được gửi quà đang chờ giao.");
        if(balance(owner)<0)throw new BusinessException("Khách đang thiếu điểm do trả hàng. Hãy hủy lượt đổi để hoàn điểm.");
        jdbc.update("UPDATE loyalty_redemption SET status='SHIPPING',shipping_carrier=?,tracking_code=?,shipped_at=?,processed_by=? WHERE id=?",
                cleanCarrier,cleanTracking,now(),admin.getId(),redemptionId);
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void confirmReceived(long customerId,long redemptionId){
        lockCustomer(customerId);Redemption redemption=lockRedemption(customerId,redemptionId);
        if("DELIVERY".equals(redemption.deliveryMethod())&&"FULFILLED".equals(redemption.status()))return;
        if(!redemption.canConfirmReceipt())throw new BusinessException("Chỉ được xác nhận quà giao tận nơi đang vận chuyển.");
        jdbc.update("UPDATE loyalty_redemption SET status='FULFILLED',processed_at=?,delivered_at=?,processed_by=NULL WHERE id=?",now(),now(),redemptionId);
    }

    @Transactional
    public void restock(long rewardId,int quantity,SalesActor actor){
        access.requireAdmin(actor);
        if(quantity<1||quantity>1000)throw new BusinessException("Số quà bổ sung từ 1 đến 1.000.");
        if(jdbc.update("UPDATE loyalty_reward SET stock=stock+? WHERE id=? AND stock<=100000-?",quantity,rewardId,quantity)!=1)
            throw new BusinessException("Không thể bổ sung quà: mã không tồn tại hoặc tồn quá giới hạn.");
    }

    private void cancelInternal(long customerId,long redemptionId,Long adminId){
        lockCustomer(customerId);
        Redemption redemption=lockRedemption(customerId,redemptionId);
        if("CANCELLED".equals(redemption.status()))return;
        if(!"PENDING".equals(redemption.status()))throw new BusinessException("Quà đã giao hoặc đã bàn giao vận chuyển, không thể hủy lượt đổi.");
        jdbc.update("UPDATE loyalty_reward SET stock=stock+1 WHERE id=?",redemption.rewardId());
        jdbc.update("UPDATE loyalty_redemption SET status='CANCELLED',processed_at=?,processed_by=? WHERE id=?",now(),adminId,redemptionId);
        addEntry(customerId,null,"CANCEL",redemptionId,redemption.pointsCost(),"Hoàn điểm hủy quà: "+redemption.rewardName());
    }

    private Redemption lockRedemption(long customerId,long redemptionId){
        var rows=jdbc.query(REDEMPTIONS+" WHERE r.id=? AND r.customer_id=? FOR UPDATE",REDEMPTION,redemptionId,customerId);
        if(rows.isEmpty())throw new ResourceNotFoundException("Không tìm thấy lượt đổi quà.");
        return rows.getFirst();
    }

    // Mọi thay đổi điểm của cùng khách khóa cùng một hàng, tránh đổi vượt số dư khi bấm đồng thời.
    private boolean lockCustomer(long id){
        var rows=jdbc.query("SELECT active FROM customer WHERE id=? FOR UPDATE",(rs,n)->rs.getBoolean(1),id);
        if(rows.isEmpty())throw new ResourceNotFoundException("Không tìm thấy tài khoản khách.");
        return rows.getFirst();
    }

    private boolean recorded(long customerId,String kind,long source){
        return jdbc.queryForObject("SELECT COUNT(*) FROM loyalty_entry WHERE customer_id=? AND kind=? AND source_id=?",Long.class,customerId,kind,source)>0;
    }
    private void addEntry(long customerId,Long invoiceId,String kind,long source,long points,String description){
        jdbc.update("INSERT INTO loyalty_entry(customer_id,invoice_id,kind,source_id,points,description,created_at) VALUES (?,?,?,?,?,?,?)",
                customerId,invoiceId,kind,source,points,description,now());
    }
    private Timestamp now(){return Timestamp.valueOf(LocalDateTime.now(clock));}
    private record Delivery(String method,String name,String phone,String address) { }
    private static Delivery validateDelivery(RewardDeliveryForm form){
        if(form==null)throw new BusinessException("Vui lòng chọn cách nhận quà.");
        if("PICKUP".equals(form.getDeliveryMethod()))return new Delivery("PICKUP",null,null,null);
        if(!"DELIVERY".equals(form.getDeliveryMethod()))throw new BusinessException("Cách nhận quà không hợp lệ.");
        String resolved=com.dienmay.common.address.VietnamAddressBook.resolve(form,form.getDeliveryAddress(),true);
        String name=required(form.getReceiverName(),2,100,"Tên người nhận"),address=required(resolved,10,255,"Địa chỉ giao quà");
        String phone=VietnamesePhone.normalize(form.getReceiverPhone());
        if(!VietnamesePhone.isMobile(phone))throw new BusinessException("Số điện thoại người nhận không hợp lệ.");
        return new Delivery("DELIVERY",name,phone,address);
    }
    private static String required(String raw,int min,int max,String label){
        String value=raw==null?"":raw.strip();
        if(value.length()<min||value.length()>max)throw new BusinessException(label+" phải từ "+min+" đến "+max+" ký tự.");
        return value;
    }
    private static void validateToken(String token){
        try{if(token==null||!UUID.fromString(token).toString().equals(token))throw new IllegalArgumentException();}
        catch(IllegalArgumentException error){throw new BusinessException("Yêu cầu đổi quà không hợp lệ. Vui lòng tải lại trang.");}
    }
    private List<Reward> rewards(boolean includeInactive){
        return jdbc.query("SELECT * FROM loyalty_reward"+(includeInactive?"":" WHERE active=true")+" ORDER BY points_cost,id",REWARD);
    }
    private static final RowMapper<Reward> REWARD=(rs,n)->new Reward(rs.getLong("id"),rs.getString("name"),rs.getString("description"),
            rs.getString("icon"),rs.getLong("points_cost"),rs.getBigDecimal("reference_value"),rs.getInt("stock"),rs.getBoolean("active"),UUID.randomUUID().toString(),rs.getString("image_url"),
            "VOUCHER".equals(rs.getString("reward_type"))?new VoucherOffer(rs.getInt("voucher_percent"),rs.getBigDecimal("voucher_min_order"),rs.getBigDecimal("reference_value"),rs.getInt("voucher_valid_days")):null);
    private static final String REDEMPTIONS="SELECT r.*,c.full_name,c.phone FROM loyalty_redemption r JOIN customer c ON c.id=r.customer_id";
    private static final RowMapper<Redemption> REDEMPTION=(rs,n)->new Redemption(rs.getLong("id"),rs.getLong("customer_id"),rs.getString("full_name"),
            rs.getString("phone"),rs.getLong("reward_id"),rs.getString("reward_name"),rs.getLong("points_cost"),rs.getString("status"),rs.getTimestamp("created_at").toLocalDateTime(),
            rs.getString("delivery_method"),rs.getString("receiver_name"),rs.getString("receiver_phone"),rs.getString("delivery_address"),
            rs.getString("shipping_carrier"),rs.getString("tracking_code"),rs.getTimestamp("shipped_at")==null?null:rs.getTimestamp("shipped_at").toLocalDateTime(),
            rs.getTimestamp("delivered_at")==null?null:rs.getTimestamp("delivered_at").toLocalDateTime(),rs.getBigDecimal("shipping_fee"));
}
