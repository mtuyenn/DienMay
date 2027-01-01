package com.dienmay.warranty.service;
import com.dienmay.warranty.dto.*;
import com.dienmay.warranty.entity.*;
import com.dienmay.warranty.repository.*;
import com.dienmay.warranty.mapper.WarrantyTicketMapper;
import com.dienmay.sales.security.SalesAccess;
import com.dienmay.warranty.security.WarrantyReadPolicy;
import com.dienmay.sales.security.SalesActor;
import com.dienmay.common.VietnamesePhone;
import com.dienmay.inventory.serial.*;
import com.dienmay.organization.repository.EmployeeRepository;
import com.dienmay.common.exception.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.prepost.PreAuthorize;
import java.util.*;
@Service @Transactional(readOnly=true)
public class WarrantyQueryService {
    private final WarrantyRepository warranties;private final WarrantyTicketRepository tickets;
    private final WarrantyTicketHistoryRepository histories;private final WarrantyStatusPolicy policy;
    private final SerialNumberRules rules;
    private final SalesAccess access;private final WarrantyTicketMapper mapper;private final EmployeeRepository employees;
    private final org.springframework.beans.factory.ObjectProvider<WarrantyTicketImageRepository> ticketImages;
    public WarrantyQueryService(WarrantyRepository warranties,WarrantyTicketRepository tickets,
            WarrantyTicketHistoryRepository histories,WarrantyStatusPolicy policy,SerialNumberRules rules,
            SalesAccess access,WarrantyTicketMapper mapper,EmployeeRepository employees){
        this(warranties,tickets,histories,policy,rules,access,mapper,employees,null);
    }
    @org.springframework.beans.factory.annotation.Autowired
    public WarrantyQueryService(WarrantyRepository warranties,WarrantyTicketRepository tickets,
            WarrantyTicketHistoryRepository histories,WarrantyStatusPolicy policy,SerialNumberRules rules,
            SalesAccess access,WarrantyTicketMapper mapper,EmployeeRepository employees,
            org.springframework.beans.factory.ObjectProvider<WarrantyTicketImageRepository> ticketImages){
        this.warranties=warranties;this.tickets=tickets;this.histories=histories;this.policy=policy;this.rules=rules;
        this.access=access;this.mapper=mapper;this.employees=employees;this.ticketImages=ticketImages;
    }
    public Optional<PublicWarrantyView> publicLookup(String serialNo){
        String serial=normalize(serialNo);if(serial==null)return Optional.empty();
        return warranties.findAllBySerialItemSerialNoOrderByCreatedAtDescIdDesc(serial).stream()
            .filter(w->w.getStatus()==WarrantyStatus.ACTIVE && soldToCustomer(w.getSerialItem().getStatus()))
            .findFirst().map(w->{var result=policy.evaluate(w);
                var allTickets=tickets.findAllByWarrantyIdOrderByReceivedAtAscIdAsc(w.getId());
                var open=allTickets.stream().filter(t->t.getStatus().isOpen()).findFirst();
                var past=allTickets.stream().map(t->new PublicWarrantyView.PastTicket(t.getStatus(),t.getReceivedAt(),t.getCompletedAt(),t.getReturnedAt())).toList();
                var product=w.getSerialItem().getProduct();
                String catName=product.getCategory()!=null?product.getCategory().getName():null;
                String brandName=product.getBrand()!=null?product.getBrand().getName():null;
                return new PublicWarrantyView(product.getName(),w.getStartDate(),w.getEndDate(),
                    result.valid(),result.daysRemaining(),open.map(WarrantyTicket::getStatus).orElse(null),
                    catName,brandName,isHomeWarrantyCategory(catName),past);});
    }
    public Optional<PublicTicketView> publicTrack(String ticketCode,String serialNo){
        String serial=normalize(serialNo);if(serial==null || ticketCode==null || ticketCode.isBlank())return Optional.empty();
        return tickets.findByCodeAndSerialItemSerialNo(ticketCode.strip(),serial)
            // So sánh Java chính xác cả mã: collation DB không phân biệt chữ hoa thường.
            .filter(t->t.getCode().equals(ticketCode.strip()) && t.getSerialItem().getSerialNo().equals(serial))
            .map(t->{
                return new PublicTicketView(t.getStatus(),t.getReceivedAt(),t.getCompletedAt(),t.getReturnedAt(),
                    histories.findAllByTicketIdOrderByChangedAtAscIdAsc(t.getId()).stream()
                        .map(h->new PublicTicketView.Event(h.getToStatus(),h.getChangedAt())).toList());
            });
    }
    public List<StaffWarrantyView> staffLookup(String serialNo,String phone,SalesActor actor){
        access.validate(actor);
        // Nhân viên bảo hành được đọc xuyên chi nhánh; quyền ghi vẫn giới hạn tại WarrantyTicketService.
        List<Warranty> found;
        if(serialNo!=null&&!serialNo.isBlank())found=warranties.findAllBySerialItemSerialNoOrderByCreatedAtDescIdDesc(rules.normalize(serialNo));
        else {String canonical=VietnamesePhone.normalize(phone);if(!VietnamesePhone.isMobile(canonical))throw new BusinessException("Số điện thoại không hợp lệ.");found=warranties.findAllByCustomerPhoneOrderByCreatedAtDescIdDesc(canonical);}
        return found.stream().map(w->{
            boolean full=WarrantyReadPolicy.local(actor,w.getInvoiceItem().getInvoice().getBranch().getId());
            return new StaffWarrantyView(w.getId(),w.getSerialItem().getSerialNo(),w.getSerialItem().getProduct().getName(),
                full?w.getCustomerName():"Khách hàng chi nhánh khác",WarrantyReadPolicy.phone(w.getCustomerPhone(),full),
                w.getInvoiceItem().getInvoice().getId(),w.getInvoiceItem().getInvoice().getCode(),
                w.getInvoiceItem().getInvoice().getBranch().getId(),w.getStartDate(),w.getEndDate(),w.getStatus().name(),
                tickets.findAllByWarrantyIdOrderByReceivedAtAscIdAsc(w.getId()).stream().map(t->{
                    boolean ticketFull=WarrantyReadPolicy.local(actor,t.getBranch().getId());
                    return new StaffWarrantyView.Ticket(WarrantyReadPolicy.ticket(mapper.view(t),ticketFull),
                        histories.findAllByTicketIdOrderByChangedAtAscIdAsc(t.getId()).stream().map(h->
                            WarrantyReadPolicy.event(h,!ticketFull||h.getActorId()==null?"Hệ thống":employees.findById(h.getActorId()).map(e->e.getFullName()).orElse("Tài khoản không còn tồn tại"),ticketFull)).toList());
                }).toList());
        }).toList();
    }
    @PreAuthorize("hasRole('CUSTOMER') and principal.customerId == #customerId")
    public List<CustomerWarrantyView> customerWarranties(Long customerId){
        // Không suy quyền sở hữu từ phone: chưa xác minh và khách tự sửa được.
        return warranties.findCustomerWarranties(customerId).stream().map(w->{var result=policy.evaluate(w);
            return new CustomerWarrantyView(w.getId(),w.getSerialItem().getSerialNo(),w.getSerialItem().getProduct().getName(),
                w.getInvoiceItem().getInvoice().getCode(),w.getStartDate(),w.getEndDate(),w.getStatus().name(),result.valid(),result.daysRemaining());}).toList();
    }
    private boolean soldToCustomer(SerialStatus status){return status==SerialStatus.SOLD || status==SerialStatus.IN_WARRANTY_REPAIR;}
    private boolean isHomeWarrantyCategory(String categoryName){
        if(categoryName==null)return false;
        String lower=categoryName.trim().toLowerCase(Locale.ROOT);
        return lower.contains("tivi")||lower.contains("tủ lạnh")||lower.contains("máy giặt")
            ||lower.contains("máy lạnh")||lower.contains("điều hòa")||lower.contains("bếp điện âm")
            ||lower.contains("máy sấy")||lower.contains("máy nước nóng");
    }
    private String normalize(String raw){try{return rules.normalize(raw);}catch(BusinessException invalid){return null;}}
}
