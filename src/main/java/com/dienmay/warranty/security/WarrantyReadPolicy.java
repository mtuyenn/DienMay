package com.dienmay.warranty.security;

import com.dienmay.sales.security.SalesActor;
import com.dienmay.warranty.dto.WarrantyTicketView;
import com.dienmay.warranty.dto.StaffWarrantyView;
import com.dienmay.warranty.entity.WarrantyTicketHistory;

public final class WarrantyReadPolicy {
    private WarrantyReadPolicy() { }
    public static boolean local(SalesActor actor,Long branchId){
        return actor.hasRole("ADMIN")||java.util.Objects.equals(actor.branchId(),branchId);
    }
    public static String phone(String phone,boolean full){
        if(full||phone==null)return phone;
        return "******"+phone.substring(Math.max(0,phone.length()-4));
    }
    public static WarrantyTicketView ticket(WarrantyTicketView t,boolean full){
        if(full)return t;
        return new WarrantyTicketView(t.id(),t.code(),t.warrantyId(),t.serialItemId(),t.serialNo(),t.branchId(),t.status(),
                null,t.outOfWarranty(),null,null,null,null,t.receivedAt(),t.completedAt(),t.returnedAt(),null);
    }
    public static StaffWarrantyView.Event event(WarrantyTicketHistory h,String actorName,boolean full){
        return new StaffWarrantyView.Event(h.getFromStatus(),h.getToStatus(),h.getActorType(),
                full?h.getActorId():null,full?actorName:"Nhân viên chi nhánh khác",full?h.getNote():null,h.getChangedAt());
    }
}
