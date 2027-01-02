package com.dienmay.orders;
import com.dienmay.orders.web.StaffOrderController;
import com.dienmay.orders.service.*;
import com.dienmay.orders.dto.*;
import com.dienmay.orders.entity.*;
import com.dienmay.auth.AppUserDetails;
import com.dienmay.organization.entity.*;
import com.dienmay.config.SecurityConfig;
import com.dienmay.customer.auth.CustomerUserDetails;
import com.dienmay.customer.entity.Customer;
import com.dienmay.common.exception.ResourceNotFoundException;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.data.domain.Page;
import org.junit.jupiter.api.*;
import java.time.*;
import java.math.BigDecimal;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
@WebMvcTest(StaffOrderController.class) @Import({SecurityConfig.class,StaffOrderRules.class})
class StaffOrderWebTest extends com.dienmay.support.ActiveEmployeeWebFixture {
    @Autowired MockMvc mvc;
    @MockitoBean StaffOrderService service;@MockitoBean StaffOrderQueryService queries;
    MockHttpSession staff(String code){Employee e=new Employee();ReflectionTestUtils.setField(e,"id",1L);e.setUsername("nv");e.setPasswordHash("hash");e.setFullName("Nhân viên");Branch b=new Branch();ReflectionTestUtils.setField(b,"id",1L);e.setBranch(b);Role r=new Role();ReflectionTestUtils.setField(r,"code",code);e.setRole(r);var principal=new AppUserDetails(e);var session=new MockHttpSession();session.setAttribute(SecurityConfig.EMPLOYEE_CONTEXT,new SecurityContextImpl(UsernamePasswordAuthenticationToken.authenticated(principal,null,principal.getAuthorities())));return session;}
    @BeforeEach void setup(){when(queries.search(any(),any(),any(),any(),any(),any(),anyInt(),any())).thenReturn(Page.empty());}
    @Test void list_nonAdmin_forbidden()throws Exception{mvc.perform(get("/staff/orders").session(staff("WAREHOUSE"))).andExpect(status().isForbidden());mvc.perform(get("/staff/orders").session(staff("STAFF"))).andExpect(status().isForbidden());}
    @Test void list_admin_allowed()throws Exception{mvc.perform(get("/staff/orders").session(staff("ADMIN")).param("from","2026-10-01").param("to","2026-10-15")).andExpect(status().isOk());verify(queries).search(isNull(),isNull(),eq(LocalDate.of(2026,10,1)),eq(LocalDate.of(2026,10,15)),isNull(),isNull(),eq(0),any());}
    @Test @com.dienmay.support.TestCase("TC-WEB-27")
    void detail_missingOrder_returns404()throws Exception{when(queries.detail(eq(9L),any())).thenThrow(new ResourceNotFoundException("Không tìm thấy đơn hàng."));mvc.perform(get("/staff/orders/9").session(staff("ADMIN"))).andExpect(status().isNotFound());}
    @Test void list_customerOnly_employeeLogin()throws Exception{Customer c=new Customer();c.setEmail("khach@example.test");c.setPasswordHash("hash");c.setFullName("Khách");var principal=new CustomerUserDetails(c);var session=new MockHttpSession();session.setAttribute(SecurityConfig.CUSTOMER_CONTEXT,new SecurityContextImpl(UsernamePasswordAuthenticationToken.authenticated(principal,null,principal.getAuthorities())));mvc.perform(get("/staff/orders").session(session)).andExpect(redirectedUrlPattern("**/login"));}
    @Test void transition_missingCsrf_forbidden()throws Exception{mvc.perform(post("/staff/orders/1/transition").session(staff("ADMIN")).param("version","1").param("target","CONFIRMED")).andExpect(status().isForbidden());verifyNoInteractions(service);}
    @Test void transition_staleVersion_flashErrorAndRedirect()throws Exception{when(service.change(eq(1L),eq(0L),eq(OrderStatus.CONFIRMED),any(),any(),any())).thenThrow(new com.dienmay.common.exception.BusinessException("Đơn đã được cập nhật, tải lại."));mvc.perform(post("/staff/orders/1/transition").session(staff("ADMIN")).with(csrf()).param("version","0").param("target","CONFIRMED")).andExpect(redirectedUrl("/staff/orders/1")).andExpect(flash().attribute("error","Đơn đã được cập nhật, tải lại."));}
    @Test void transition_shippingWithoutCarrierOrTracking_flashesErrorAndNeverCallsService()throws Exception{
        mvc.perform(post("/staff/orders/1/transition").session(staff("ADMIN")).with(csrf()).param("version","1").param("target","SHIPPING"))
            .andExpect(redirectedUrl("/staff/orders/1"))
            .andExpect(flash().attributeExists("error"));
        verifyNoInteractions(service);
    }
    @Test void transition_adminCannotStartShippingEvenWithCarrierAndTracking()throws Exception{
        mvc.perform(post("/staff/orders/1/transition").session(staff("ADMIN")).with(csrf()).param("version","1").param("target","SHIPPING").param("shippingCarrier","Giao Hàng Nhanh (GHN)").param("trackingCode","GHN12345678"))
            .andExpect(redirectedUrl("/staff/orders/1"))
            .andExpect(flash().attributeExists("error"));
        verifyNoInteractions(service);
    }
    @Test void detail_adminShippingCod_showsShippingInfoAndCompleteCodForm()throws Exception{
        var order=new OrderView(1L,"DH-TEST",OrderStatus.SHIPPING,"HQ",DeliveryType.DELIVERY,OrderPaymentMethod.COD,"Khách","0901234567","123 HN",null,null,new BigDecimal("100"),BigDecimal.ZERO,new BigDecimal("100"),null,LocalDateTime.now(),null,null,BigDecimal.ZERO,"Giao Hàng Nhanh (GHN)","GHN99887766",LocalDateTime.now(),List.of(),List.of());
        when(queries.detail(eq(1L),any())).thenReturn(new StaffOrderDetail(order,2L,null,List.of(new StaffOrderDetail.SerialLine(2L,"Máy","SERIAL-QA",com.dienmay.inventory.serial.SerialStatus.RESERVED,false))));
        mvc.perform(get("/staff/orders/1").session(staff("ADMIN"))).andExpect(status().isOk())
            .andExpect(content().string(org.hamcrest.Matchers.containsString("SERIAL-QA")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("GHN99887766")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Nhân viên giao hàng xử lý giao nhận")))
            .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("name=\"target\" value=\"COMPLETED\""))))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Hủy đơn và nhả hàng")));
    }
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({"ADMIN,PLACED,PAID,true","ADMIN,CONFIRMED,PAID,true","ADMIN,SHIPPING,PAID,true"})
    void detail_cancellationPolicy_adminCanCancelOpenOrders(String role,String state,String payment,boolean canCancel)throws Exception{
        var order=new OrderView(1L,"DH-POLICY",OrderStatus.valueOf(state),"HQ",DeliveryType.DELIVERY,
            OrderPaymentMethod.ONLINE,"Khách","0901234567","123 HN",null,BigDecimal.TEN,BigDecimal.TEN,null,LocalDateTime.now(),null,payment,BigDecimal.TEN,List.of(),List.of());
        when(queries.detail(eq(1L),any())).thenReturn(new StaffOrderDetail(order,1L,null,List.of()));
        mvc.perform(get("/staff/orders/1").session(staff(role))).andExpect(status().isOk())
            .andExpect(content().string(canCancel?org.hamcrest.Matchers.containsString("Hủy đơn và nhả hàng"):org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("Hủy đơn và nhả hàng"))));
    }
}
