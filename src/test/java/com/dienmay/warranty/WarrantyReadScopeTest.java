package com.dienmay.warranty;

import com.dienmay.catalog.entity.Product;
import com.dienmay.inventory.serial.*;
import com.dienmay.organization.entity.*;
import com.dienmay.organization.repository.*;
import com.dienmay.sales.entity.*;
import com.dienmay.sales.repository.InvoiceItemRepository;
import com.dienmay.sales.security.SalesActor;
import com.dienmay.warranty.entity.*;
import com.dienmay.warranty.mapper.WarrantyTicketMapper;
import com.dienmay.warranty.repository.*;
import com.dienmay.sales.security.SalesAccess;
import com.dienmay.warranty.service.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.test.util.ReflectionTestUtils;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class WarrantyReadScopeTest {
    WarrantyRepository warranties=mock(WarrantyRepository.class);
    WarrantyTicketRepository tickets=mock(WarrantyTicketRepository.class);
    WarrantyTicketHistoryRepository histories=mock(WarrantyTicketHistoryRepository.class);
    EmployeeRepository employees=mock(EmployeeRepository.class);
    InvoiceItemRepository invoiceItems=mock(InvoiceItemRepository.class);
    SalesAccess access=new SalesAccess(employees);
    WarrantyTicketMapper mapper=new WarrantyTicketMapper();
    WarrantyStatusPolicy policy=new WarrantyStatusPolicy(Clock.systemUTC());
    WarrantyQueryService queries=new WarrantyQueryService(warranties,tickets,histories,policy,new SerialNumberRules(),access,mapper,employees);
    WarrantyScreenService screens=new WarrantyScreenService(queries,warranties,tickets,histories,access,mapper,policy,new SerialNumberRules(),mock(BranchRepository.class),employees,invoiceItems);
    Branch hq=branch(1),foreign=branch(2);
    Invoice invoice;Warranty warranty;SerialItem serial;
    static Branch branch(long id){var b=new Branch();ReflectionTestUtils.setField(b,"id",id);b.setName("CN"+id);return b;}
    SalesActor actor(String role,long branch){
        var employee=new Employee();ReflectionTestUtils.setField(employee,"id",9L);employee.setBranch(branch==1?hq:foreign);
        var r=new Role();ReflectionTestUtils.setField(r,"code",role);employee.setRole(r);when(employees.findSalesActor(9L)).thenReturn(Optional.of(employee));
        return new SalesActor(9L,branch,Set.of("ROLE_"+role));
    }
    InvoiceItem line(long id,String name,SerialItem serial){
        var item=new InvoiceItem();ReflectionTestUtils.setField(item,"id",id);var product=new Product();product.setName(name);item.setProduct(product);item.setSerialItem(serial);item.setInvoice(invoice);item.setQuantity(1);item.setUnitPrice(BigDecimal.TEN);item.setLineTotal(BigDecimal.TEN);return item;
    }
    @BeforeEach void fixture(){
        invoice=new Invoice();invoice.setBranch(foreign);invoice.setCode("HD-FOREIGN");invoice.setCustomerName("Tên riêng khách");invoice.setCustomerPhone("0912345678");invoice.setTotalAmount(new BigDecimal("20"));
        serial=new SerialItem();serial.setSerialNo("SERIAL-TEST");ReflectionTestUtils.setField(serial,"id",3L);
        var covered=line(10,"Thiết bị bảo hành",serial);serial.setProduct(covered.getProduct());
        warranty=new Warranty();ReflectionTestUtils.setField(warranty,"id",11L);warranty.setInvoiceItem(covered);warranty.setSerialItem(serial);warranty.setCustomerName("Tên riêng khách");warranty.setCustomerPhone("0912345678");
        when(warranties.findAllByInvoiceItemInvoiceId(7L)).thenReturn(List.of(warranty));
        when(invoiceItems.findAllByInvoiceIdOrderByIdAsc(7L)).thenReturn(List.of(covered,line(12,"Phụ kiện không liên quan",null)));
    }
    @Test void nonAdminRoles_deniedWarrantyReadEndpoint_authorizationPolicy_verified(){
        assertThatThrownBy(()->screens.invoice(7L,actor("STAFF",1))).isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        assertThatThrownBy(()->screens.invoice(7L,actor("WAREHOUSE",1))).isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        assertThatThrownBy(()->queries.staffLookup("SERIAL-TEST",null,actor("STAFF",1))).isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
    }
    @Test void admin_keepsFullChainInvoiceAccess_authorizationPolicy_verified(){var view=screens.invoice(7L,actor("ADMIN",1));assertThat(view.total()).isEqualByComparingTo("20");assertThat(view.lines()).hasSize(2);assertThat(view.customerPhone()).isEqualTo("0912345678");}
    @Test void admin_lookup_returnsFullTicketAndHistoryDetails(){
        var ticket=new WarrantyTicket();ReflectionTestUtils.setField(ticket,"id",15L);ticket.setWarranty(warranty);ticket.setSerialItem(serial);ticket.setBranch(foreign);ticket.setStatus(WarrantyTicketStatus.RECEIVED);ticket.setCode("BH-TEST");ticket.setIssueDescription("Lỗi nội bộ");ticket.setDiagnosis("Chẩn đoán nội bộ");
        var event=new WarrantyTicketHistory(ticket,null,WarrantyTicketStatus.RECEIVED,99L,"Ghi chú riêng",LocalDateTime.now());
        when(warranties.findAllBySerialItemSerialNoOrderByCreatedAtDescIdDesc("SERIAL-TEST")).thenReturn(List.of(warranty));
        when(tickets.findAllByWarrantyIdOrderByReceivedAtAscIdAsc(11L)).thenReturn(List.of(ticket));when(histories.findAllByTicketIdOrderByChangedAtAscIdAsc(15L)).thenReturn(List.of(event));
        var result=queries.staffLookup("SERIAL-TEST",null,actor("ADMIN",1)).getFirst();
        assertThat(result.serialNo()).isEqualTo("SERIAL-TEST");assertThat(result.customerPhone()).isEqualTo("0912345678");
        var detail=result.tickets().getFirst();assertThat(detail.detail().status()).isEqualTo(WarrantyTicketStatus.RECEIVED);
        assertThat(detail.detail().issueDescription()).isEqualTo("Lỗi nội bộ");
    }
    @Test void invoice_noWarrantyRecord_returnsNotFound(){
        assertThatThrownBy(()->screens.invoice(999L,actor("ADMIN",1)))
            .isInstanceOf(com.dienmay.common.exception.ResourceNotFoundException.class);
        verify(invoiceItems,never()).findAllByInvoiceIdOrderByIdAsc(999L);
    }
}
