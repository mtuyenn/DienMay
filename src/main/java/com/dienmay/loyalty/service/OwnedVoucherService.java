package com.dienmay.loyalty.service;

import com.dienmay.common.exception.BusinessException;
import com.dienmay.marketing.dto.VoucherPreview;
import com.dienmay.loyalty.dto.LoyaltyViews;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.math.*;
import java.time.*;
import java.util.*;

@Service @Transactional(readOnly=true)
public class OwnedVoucherService {
    public record Owned(long id,String code,long customerId,int percent,BigDecimal minOrder,BigDecimal maxDiscount,
            LocalDateTime expiresAt,LocalDateTime usedAt,String status,boolean eligible){
        public String conditions(){return "Giảm "+percent+"% · Đơn từ "+LoyaltyViews.money(minOrder)+"đ · Tối đa "+LoyaltyViews.money(maxDiscount)+"đ · 1 lần, không cộng mã khác";}
        public String statusLabel(){return switch(status){case "USED"->"Đã dùng";case "EXPIRED"->"Hết hạn";default->"Còn hiệu lực";};}
    }
    private final JdbcTemplate jdbc;private final Clock clock;
    public OwnedVoucherService(JdbcTemplate jdbc,Clock clock){this.jdbc=jdbc;this.clock=clock;}
    public static boolean personal(String code){return code!=null&&code.toUpperCase(Locale.ROOT).startsWith("LP-");}
    public List<Owned> wallet(long customerId,BigDecimal subtotal){return rows(" WHERE customer_id=? ORDER BY id DESC LIMIT 100",subtotal,customerId);}
    private List<Owned> rows(String sql,BigDecimal subtotal,Object... args){
        var now=LocalDateTime.now(clock);
        return jdbc.query("SELECT * FROM loyalty_voucher"+sql,(rs,n)->{
            var expiry=rs.getTimestamp("expires_at").toLocalDateTime();var used=rs.getTimestamp("used_at");
            String status=used!=null?"USED":(!now.isBefore(expiry)?"EXPIRED":"AVAILABLE");
            var min=rs.getBigDecimal("min_order_amount");
            return new Owned(rs.getLong("id"),rs.getString("code"),rs.getLong("customer_id"),rs.getInt("discount_percent"),min,rs.getBigDecimal("max_discount_amount"),expiry,used==null?null:used.toLocalDateTime(),status,"AVAILABLE".equals(status)&&(subtotal==null||subtotal.compareTo(min)>=0));
        },args);
    }
    public VoucherPreview preview(String code,BigDecimal subtotal,Long customerId){
        try{var voucher=owned(code,customerId,false);BigDecimal discount=discount(voucher,subtotal);return new VoucherPreview(true,code,discount,subtotal.subtract(discount),"Đã áp dụng 1 mã: "+voucher.conditions());}
        catch(BusinessException error){return new VoucherPreview(false,code,BigDecimal.ZERO,subtotal==null?BigDecimal.ZERO:subtotal,error.getMessage());}
    }
    private Owned owned(String code,Long customerId,boolean lock){
        if(customerId==null)throw new BusinessException("Vui lòng đăng nhập tài khoản sở hữu voucher.");
        var rows=rows(" WHERE code=? AND customer_id=?"+(lock?" FOR UPDATE":""),null,code,customerId);
        if(rows.isEmpty())throw new BusinessException("Voucher không tồn tại trong tài khoản của bạn.");return rows.getFirst();
    }
    private BigDecimal discount(Owned voucher,BigDecimal subtotal){
        if(!"AVAILABLE".equals(voucher.status()))throw new BusinessException("Voucher đã dùng hoặc đã hết hạn.");
        if(subtotal==null||subtotal.compareTo(voucher.minOrder())<0)throw new BusinessException("Voucher yêu cầu đơn từ "+LoyaltyViews.money(voucher.minOrder())+"đ sau ưu đãi sản phẩm.");
        return subtotal.multiply(BigDecimal.valueOf(voucher.percent())).divide(BigDecimal.valueOf(100),0,RoundingMode.DOWN)
                .min(voucher.maxDiscount()).min(subtotal.subtract(BigDecimal.valueOf(1000)).max(BigDecimal.ZERO)).setScale(0,RoundingMode.DOWN);
    }
    @Transactional(propagation=Propagation.MANDATORY)
    public BigDecimal reserve(String code,BigDecimal subtotal,Long customerId){
        var voucher=owned(code,customerId,true);var discount=discount(voucher,subtotal);
        jdbc.update("UPDATE loyalty_voucher SET used_at=? WHERE id=?",LocalDateTime.now(clock),voucher.id());return discount;
    }
    @Transactional(propagation=Propagation.MANDATORY)
    public void attach(String code,long customerId,long orderId){
        if(jdbc.update("UPDATE loyalty_voucher SET used_order_id=? WHERE code=? AND customer_id=? AND used_at IS NOT NULL AND used_order_id IS NULL",orderId,code,customerId)!=1)
            throw new BusinessException("Không thể ghi nhận voucher cho đơn. Vui lòng thử lại.");
    }
    @Transactional(propagation=Propagation.MANDATORY)
    public void releaseOrder(long orderId){jdbc.update("UPDATE loyalty_voucher SET used_at=NULL,used_order_id=NULL WHERE used_order_id=?",orderId);}
}
