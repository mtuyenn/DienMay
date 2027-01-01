package com.dienmay.warranty;

import com.dienmay.warranty.service.WarrantyTicketImageService;
import com.dienmay.warranty.repository.*;
import com.dienmay.warranty.entity.*;
import com.dienmay.sales.security.SalesAccess;
import com.dienmay.inventory.service.PrivateEvidenceStorage;
import com.dienmay.organization.repository.EmployeeRepository;
import com.dienmay.organization.entity.*;
import com.dienmay.sales.security.SalesActor;
import com.dienmay.common.exception.ResourceNotFoundException;
import org.junit.jupiter.api.*;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.security.access.AccessDeniedException;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.assertj.core.api.Assertions.*;

class WarrantyTicketImageServiceTest {
    final WarrantyTicketImageRepository images=mock(WarrantyTicketImageRepository.class);
    final WarrantyTicketRepository tickets=mock(WarrantyTicketRepository.class);
    final EmployeeRepository employees=mock(EmployeeRepository.class);
    final PrivateEvidenceStorage storage=mock(PrivateEvidenceStorage.class);
    final WarrantyTicketImageService service=new WarrantyTicketImageService(images,tickets,new SalesAccess(employees),storage);
    final String key="warranty/10/00000000-0000-0000-0000-000000000000.png";
    @BeforeEach void setup(){
        Branch branch=new Branch();ReflectionTestUtils.setField(branch,"id",2L);branch.setActive(true);
        WarrantyTicket ticket=new WarrantyTicket();ticket.setBranch(branch);
        when(tickets.findById(10L)).thenReturn(Optional.of(ticket));
        WarrantyTicketImage image=new WarrantyTicketImage();image.setImageUrl(key);
        ReflectionTestUtils.setField(image,"id",20L);
        when(images.findByIdAndTicketId(20L,10L)).thenReturn(Optional.of(image));
        when(images.findByTicketIdOrderByIdAsc(10L)).thenReturn(List.of(image));
        when(storage.read(key)).thenReturn(new byte[]{1,2});
    }
    SalesActor actor(String code,long branchId){
        Role role=new Role();ReflectionTestUtils.setField(role,"code",code);
        Branch branch=new Branch();ReflectionTestUtils.setField(branch,"id",branchId);branch.setActive(true);
        Employee employee=new Employee();employee.setBranch(branch);employee.setRole(role);employee.setActive(true);
        when(employees.findSalesActor(1L)).thenReturn(Optional.of(employee));
        return new SalesActor(1L,branchId,Set.of("ROLE_"+code));
    }
    @Test void load_whenAdminSameBranch_returnsPrivateImage(){
        var result=service.load(10L,20L,actor("ADMIN",2));
        assertThat(result.contentType()).isEqualTo("image/png");assertThat(result.bytes()).containsExactly(1,2);
    }
    @Test void load_whenAdmin_returnsForeignImage(){
        assertThat(service.load(10L,20L,actor("ADMIN",1)).bytes()).hasSize(2);
    }
    @Test void load_whenStaff_deniesAccess(){
        var actor=actor("STAFF",1);
        assertThatThrownBy(()->service.load(10L,20L,actor)).isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(storage);
    }
    @Test void load_whenWarehouse_deniesAccess(){
        var actor=actor("WAREHOUSE",2);
        assertThatThrownBy(()->service.load(10L,20L,actor)).isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(storage);
    }
    @Test void load_whenImageBelongsToAnotherTicket_returnsNotFound(){
        var actor=actor("ADMIN",2);
        assertThatThrownBy(()->service.load(10L,99L,actor)).isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(storage);
    }
    @Test void list_whenLocalActor_returnsProtectedRoute(){
        assertThat(service.list(10L,actor("ADMIN",2)).getFirst().imageUrl())
                .isEqualTo("/staff/warranty/tickets/10/images/20");
    }
    @Test void load_whenLegacyPublicUrl_returnsNotFound(){
        var actor=actor("ADMIN",1);
        WarrantyTicketImage image=new WarrantyTicketImage();image.setImageUrl("/uploads/private.png");
        when(images.findByIdAndTicketId(20L,10L)).thenReturn(Optional.of(image));
        assertThatThrownBy(()->service.load(10L,20L,actor)).isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(storage);
    }
}
