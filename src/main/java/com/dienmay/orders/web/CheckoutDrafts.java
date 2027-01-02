package com.dienmay.orders.web;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.*;
// Snapshot ID/qty và đơn giá hiển thị gắn token, giữ tối đa 10 form/session, gồm cả sau thành công để retry POST
// không bị giỏ đã xóa làm thay đổi fingerprint. Giá thanh toán luôn được tính lại từ DB trong service;
// unitPrices chỉ dùng để phát hiện giá Flash Sale tăng so với lúc khách xem và yêu cầu khách xác nhận lại.
public class CheckoutDrafts implements Serializable {
    private static final long serialVersionUID=1L;
    public record Draft(Long customerId,Map<Long,Integer> items,Map<Long,BigDecimal> unitPrices,
                        Map<Long,String> colors,boolean buyNow) implements Serializable {
        public Draft(Long customerId,Map<Long,Integer> items){this(customerId,items,Map.of(),Map.of(),false);}
        public Draft(Long customerId,Map<Long,Integer> items,Map<Long,BigDecimal> unitPrices){this(customerId,items,unitPrices,Map.of(),false);}
    }
    private final LinkedHashMap<String,Draft> drafts=new LinkedHashMap<>();
    private final Map<String,Long> guestOwners=new HashMap<>();
    public synchronized Long guestOwner(String token){return guestOwners.get(token);}
    public synchronized void rememberGuestOwner(String token,Long owner){
        Draft draft=drafts.get(token);
        if(draft!=null&&draft.customerId()==null)guestOwners.put(token,owner);
    }

    public synchronized String open(Long customerId,Map<Long,Integer> items,Map<Long,BigDecimal> unitPrices){
        return open(customerId,items,unitPrices,Map.of(),false);
    }
    public synchronized String open(Long customerId,Map<Long,Integer> items,Map<Long,BigDecimal> unitPrices,Map<Long,String> colors,boolean buyNow){
        String token=UUID.randomUUID().toString();
        drafts.put(token,new Draft(customerId,Map.copyOf(items),unitPrices==null?Map.of():Map.copyOf(unitPrices),Map.copyOf(colors),buyNow));
        while(drafts.size()>10){String oldest=drafts.keySet().iterator().next();drafts.remove(oldest);guestOwners.remove(oldest);}
        return token;
    }
    public synchronized Draft get(String token,Long customerId){Draft draft=drafts.get(token);return draft!=null&&Objects.equals(draft.customerId(),customerId)?draft:null;}
}
