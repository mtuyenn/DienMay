package com.dienmay.orders;

import com.dienmay.config.SecurityConfig;
import com.dienmay.customer.auth.CustomerUserDetails;
import com.dienmay.customer.entity.Customer;
import com.dienmay.orders.web.OrderLookupController;
import com.dienmay.support.ActiveEmployeeWebFixture;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import java.util.Optional;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.assertj.core.api.Assertions.assertThat;

@WebMvcTest(OrderLookupController.class)
@Import(SecurityConfig.class)
class OrderLookupWebTest extends ActiveEmployeeWebFixture {
    @Autowired MockMvc mvc;
    private MockHttpSession customer() {
        Customer c = new Customer();
        ReflectionTestUtils.setField(c,"id",1L);
        c.setEmail("owner@example.test"); c.setPasswordHash("hash"); c.setFullName("Owner");
        var principal = new CustomerUserDetails(c);
        var session = new MockHttpSession();
        session.setAttribute(SecurityConfig.CUSTOMER_CONTEXT,new SecurityContextImpl(
                UsernamePasswordAuthenticationToken.authenticated(principal,null,principal.getAuthorities())));
        return session;
    }
    @Test void lookup_whenAnonymous_redirectsToLogin() throws Exception {
        mvc.perform(get("/order-lookup").param("phone","0912345678"))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrlPattern("**/customer/login"));
    }
    @Test void lookup_whenCustomer_redirectsToOwnedOrdersWithoutGuestGrant() throws Exception {
        var session = customer();
        mvc.perform(get("/order-lookup").session(session).param("phone","0912345678"))
                .andExpect(redirectedUrl("/account/orders"));
        assertThat(session.getAttribute("GUEST_ORDER_ACCESS")).isNull();
    }
    @Test void lookup_whenEmployee_deniesAccess() throws Exception {
        mvc.perform(get("/order-lookup").with(user("admin").roles("ADMIN")))
                .andExpect(status().isForbidden());
    }
    @Test void lookup_whenCustomerRevoked_deniesAccess() throws Exception {
        var session=customer();
        when(activeCustomers.findActivePasswordHash(1L)).thenReturn(Optional.empty());
        mvc.perform(get("/order-lookup").session(session)).andExpect(status().isForbidden());
    }
    @Test void otp_whenFormerEndpointsRequested_returnsNotFoundWithoutGuestGrant() throws Exception {
        var session=customer();
        mvc.perform(post("/order-lookup/verify-otp").session(session).with(csrf()).param("otp","123456"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/order-lookup/request-otp").session(session).with(csrf()).param("phone","0912345678"))
                .andExpect(status().isNotFound());
        assertThat(session.getAttribute("GUEST_ORDER_ACCESS")).isNull();
    }
}
