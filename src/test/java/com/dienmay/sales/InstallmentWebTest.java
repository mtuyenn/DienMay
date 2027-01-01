package com.dienmay.sales;

import com.dienmay.config.SecurityConfig;
import com.dienmay.sales.dto.InstallmentSimulationView;
import com.dienmay.sales.service.InstallmentService;
import com.dienmay.sales.web.InstallmentController;
import com.dienmay.support.ActiveEmployeeWebFixture;
import com.dienmay.support.InventoryTestUsers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import java.math.BigDecimal;
import java.util.List;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({InstallmentController.class})
@Import(SecurityConfig.class)
class InstallmentWebTest extends ActiveEmployeeWebFixture {
    @Autowired MockMvc mvc;
    @MockitoBean InstallmentService installments;

    @Test
    void installmentPreview_publicStorefrontAnonymous_returnsJsonPlans() throws Exception {
        when(installments.simulate(new BigDecimal("10000000"))).thenReturn(List.of(
                new InstallmentSimulationView(1L, "TG-0-6M", "Trả góp 0% 6 tháng", "HD Saison", 6,
                        BigDecimal.ZERO, new BigDecimal("2000000"), new BigDecimal("8000000"),
                        BigDecimal.ZERO, new BigDecimal("8000000"), new BigDecimal("1333333"))));
        mvc.perform(get("/products/installment-preview").param("amount", "10000000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("TG-0-6M"))
                .andExpect(jsonPath("$[0].termMonths").value(6));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN"})
    void installments_authorizedAdmin_rendersPages(String role) throws Exception {
        when(installments.activePlans()).thenReturn(List.of());
        when(installments.listContracts(any())).thenReturn(List.of());

        mvc.perform(get("/pos/installments").with(user(InventoryTestUsers.user(role, 1, 5))))
                .andExpect(status().isOk())
                .andExpect(view().name("pos/installments"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"WAREHOUSE", "STAFF"})
    void installments_unauthorizedRoles_returnsForbidden(String role) throws Exception {
        mvc.perform(get("/pos/installments").with(user(InventoryTestUsers.user(role, 1, 5))))
                .andExpect(status().isForbidden());
        verifyNoInteractions(installments);
    }

    @Test
    void customerInstallments_anonymous_redirectsToCustomerLogin() throws Exception {
        mvc.perform(get("/account/installments"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/customer/login"));
        verifyNoInteractions(installments);
    }

    @Test
    void customerInstallments_authenticatedCustomer_rendersListAndAppliesWithCsrf() throws Exception {
        var customer = new com.dienmay.customer.entity.Customer();
        org.springframework.test.util.ReflectionTestUtils.setField(customer, "id", 9L);
        customer.setEmail("khach@example.test");
        customer.setPasswordHash("hash");
        customer.setFullName("Khách A");
        var principal = new com.dienmay.customer.auth.CustomerUserDetails(customer);
        var session = new org.springframework.mock.web.MockHttpSession();
        session.setAttribute(SecurityConfig.CUSTOMER_CONTEXT,
                new org.springframework.security.core.context.SecurityContextImpl(
                        org.springframework.security.authentication.UsernamePasswordAuthenticationToken.authenticated(
                                principal, null, principal.getAuthorities())));

        when(installments.listForCustomer(9L)).thenReturn(List.of());
        mvc.perform(get("/account/installments").session(session))
                .andExpect(status().isOk())
                .andExpect(view().name("storefront/installments/list"));

        var created = new com.dienmay.sales.dto.InstallmentContractView(
                1L, "HDTG-20270101-ABC123", 1L, "HQ", "Trả góp 0% 6 tháng", "HD Saison",
                "Khách A", "0901234567", "1234",
                new BigDecimal("11990000"), new BigDecimal("2398000"), new BigDecimal("9592000"),
                BigDecimal.ZERO, new BigDecimal("9592000"), BigDecimal.ZERO, new BigDecimal("9592000"),
                6, new BigDecimal("1598667"), com.dienmay.sales.entity.InstallmentContractStatus.PENDING_APPROVAL,
                "SP: iPhone 13", java.time.LocalDateTime.now(), null, List.of());
        when(installments.applyByCustomer(5L, 2L, "1234", "Gọi chiều", 9L)).thenReturn(created);

        mvc.perform(post("/account/installments/apply").session(session)
                        .param("productId", "5").param("planId", "2").param("idCardLast4", "1234"))
                .andExpect(status().isForbidden());

        mvc.perform(post("/account/installments/apply").session(session).with(csrf())
                        .param("productId", "5").param("planId", "2").param("idCardLast4", "1234").param("note", "Gọi chiều"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/account/installments"))
                .andExpect(flash().attributeExists("success"));
        verify(installments).applyByCustomer(5L, 2L, "1234", "Gọi chiều", 9L);

        when(installments.initiateCustomerDownPaymentVnpay(eq(1L), eq(9L), any()))
                .thenReturn("https://sandbox.vnpayment.vn/paymentv2/vpcpay.html?vnp_TxnRef=INST-1-10-DP1234");
        mvc.perform(post("/account/installments/1/down-payment/vnpay").session(session).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("https://sandbox.vnpayment.vn/paymentv2/vpcpay.html?vnp_TxnRef=INST-1-10-DP1234"));

        when(installments.initiateCustomerVnpayPayment(eq(1L), eq(11L), eq(9L), any()))
                .thenReturn("https://sandbox.vnpayment.vn/paymentv2/vpcpay.html?vnp_TxnRef=INST-1-11-ABC123");
        mvc.perform(post("/account/installments/1/schedules/11/vnpay").session(session))
                .andExpect(status().isForbidden());
        mvc.perform(post("/account/installments/1/schedules/11/vnpay").session(session).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("https://sandbox.vnpayment.vn/paymentv2/vpcpay.html?vnp_TxnRef=INST-1-11-ABC123"));

        when(installments.completeCustomerVnpayReturn(any(), eq(9L))).thenReturn(created);
        mvc.perform(get("/account/installments/vnpay/return").session(session).param("vnp_TxnRef", "INST-1-11-ABC123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/account/installments"))
                .andExpect(flash().attributeExists("success"));
    }
}
