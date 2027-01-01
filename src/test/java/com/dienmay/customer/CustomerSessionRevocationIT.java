package com.dienmay.customer;

import com.dienmay.config.SecurityConfig;
import com.dienmay.storefront.web.CartController;
import com.dienmay.support.MySqlIntegrationTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Tất cả tài khoản/đơn chỉ nằm trong Testcontainers và rollback sau mỗi ca. */
@AutoConfigureMockMvc @Transactional
class CustomerSessionRevocationIT extends MySqlIntegrationTestBase {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    @Autowired jakarta.persistence.EntityManager entities;
    String email,username,code;
    long customer,product;
    static final String OLD="SessionTest123!",NEW="ChangedSession123!";

    @BeforeEach void fixture(){
        String suffix=UUID.randomUUID().toString().replace("-","").substring(0,12);
        username="CS2"+suffix;email=suffix+"@example.test";code="CS2-"+suffix;
        jdbc.update("INSERT INTO employee(branch_id,role_id,username,password_hash,full_name) VALUES (1,(SELECT id FROM role WHERE code='ADMIN'),?,?,?)",username,encoder.encode(OLD),"Nhân viên test");
        String phone="09"+String.format("%08d",Math.floorMod(UUID.randomUUID().getLeastSignificantBits(),100000000));
        jdbc.update("INSERT INTO customer(email,phone,password_hash,full_name) VALUES (?,?,?,?)",email,phone,encoder.encode(OLD),"Khách test");
        customer=jdbc.queryForObject("SELECT id FROM customer WHERE email=?",Long.class,email);
        jdbc.update("INSERT INTO product(category_id,brand_id,sku,name,price,tracks_serial,warranty_months) VALUES (1,1,?,?,1000,0,0)",code,code);
        product=jdbc.queryForObject("SELECT id FROM product WHERE sku=?",Long.class,code);
        jdbc.update("INSERT INTO stock_quantity(branch_id,product_id,quantity) VALUES (1,?,10)",product);
        jdbc.update("INSERT INTO orders(code,place_token,request_hash,customer_id,branch_id,status,delivery_type,payment_method,receiver_name,receiver_phone,subtotal,total_amount,expires_at) VALUES (?,?,?, ?,1,'PENDING_PAYMENT','PICKUP','ONLINE','Khách test',?,1000,1000,DATE_ADD(NOW(),INTERVAL 1 HOUR))",code,UUID.randomUUID().toString(),"a".repeat(64),customer,phone);
    }
    String token(String path,MockHttpSession session)throws Exception{
        var request=mvc.perform(get(path).session(session)).andExpect(status().isOk()).andReturn().getRequest();
        return ((CsrfToken)request.getAttribute("_csrf")).getToken();
    }
    void login(MockHttpSession session,String password)throws Exception{
        mvc.perform(post("/customer/login").session(session).param("_csrf",token("/customer/login",session)).param("username",email).param("password",password)).andExpect(status().is3xxRedirection());
        assertThat(session.getAttribute(SecurityConfig.CUSTOMER_CONTEXT)).isNotNull();
    }
    void staff(MockHttpSession session)throws Exception{
        mvc.perform(post("/login").session(session).param("_csrf",token("/login",session)).param("username",username).param("password",OLD)).andExpect(redirectedUrl("/staff"));
    }
    void addToCart(MockHttpSession session)throws Exception{
        mvc.perform(post("/cart/items").session(session).param("_csrf",token("/cart",session)).param("productId",Long.toString(product))).andExpect(redirectedUrl("/cart"));
    }
    void blocked(String action,MockHttpSession session,String csrf)throws Exception{
        switch(action){
            case "account"->mvc.perform(get("/account").session(session)).andExpect(status().isForbidden());
            case "list"->mvc.perform(get("/account/orders").session(session)).andExpect(status().isForbidden());
            case "read"->mvc.perform(get("/orders/"+code).session(session)).andExpect(status().isForbidden());
            case "pay"->mvc.perform(post("/checkout/pay/"+code).session(session).param("_csrf",csrf)).andExpect(status().isForbidden());
            case "guestCancel"->mvc.perform(post("/checkout/orders/"+code+"/cancel").session(session).param("_csrf",csrf)).andExpect(status().isForbidden());
            case "checkoutRead"->mvc.perform(get("/checkout").session(session)).andExpect(status().isForbidden());
            case "checkoutWrite"->mvc.perform(post("/checkout").session(session).param("_csrf",csrf)).andExpect(status().isForbidden());
            case "cancel"->mvc.perform(post("/orders/"+code+"/cancel").session(session).param("_csrf",csrf)).andExpect(status().isForbidden());
            default->throw new IllegalArgumentException(action);
        }
        assertThat(jdbc.queryForObject("SELECT status FROM orders WHERE code=?",String.class,code)).isEqualTo("PENDING_PAYMENT");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM order_payment p JOIN orders o ON o.id=p.order_id WHERE o.code=?",Long.class,code)).isZero();
    }
    @ParameterizedTest @ValueSource(strings={"account","list","read","pay","cancel","guestCancel","checkoutRead","checkoutWrite"})
    void inactiveCustomer_revokedBeforeProtectedReadOrWrite_preservesOtherRealm(String action)throws Exception{
        var session=new MockHttpSession();staff(session);login(session,OLD);addToCart(session);
        var employee=session.getAttribute(SecurityConfig.EMPLOYEE_CONTEXT);
        var employeeCsrf=session.getAttribute(SecurityConfig.EMPLOYEE_CSRF);
        var cart=CartController.state(session);String csrf=token("/account",session);
        jdbc.update("UPDATE customer SET active=0 WHERE id=?",customer);entities.clear();
        blocked(action,session,csrf);
        assertThat(session.getAttribute(SecurityConfig.CUSTOMER_CONTEXT)).isNull();
        assertThat(session.getAttribute(SecurityConfig.CUSTOMER_CSRF)).isNull();
        assertThat(session.getAttribute(SecurityConfig.EMPLOYEE_CONTEXT)).isSameAs(employee);
        assertThat(session.getAttribute(SecurityConfig.EMPLOYEE_CSRF)).isSameAs(employeeCsrf);
        assertThat(CartController.state(session)).isSameAs(cart);assertThat(cart.snapshot()).containsEntry(product,1);
        mvc.perform(get("/staff").session(session)).andExpect(status().isOk());
        mvc.perform(get("/").session(session)).andExpect(status().isOk());
    }
    @ParameterizedTest @ValueSource(strings={"account","list","read","pay","cancel","guestCancel","checkoutRead","checkoutWrite"})
    void passwordChanged_otherSessionRevoked_currentSessionAndStaffRemain(String action)throws Exception{
        var first=new MockHttpSession();var second=new MockHttpSession();
        staff(first);login(first,OLD);staff(second);login(second,OLD);addToCart(second);
        var employee=second.getAttribute(SecurityConfig.EMPLOYEE_CONTEXT);var cart=CartController.state(second);
        String oldToken=token("/account",second);
        mvc.perform(post("/account/password").session(first).param("_csrf",token("/account",first)).param("oldPassword",OLD).param("password",NEW).param("confirmPassword",NEW)).andExpect(redirectedUrl("/account"));
        entities.clear();
        blocked(action,second,oldToken);
        assertThat(second.getAttribute(SecurityConfig.CUSTOMER_CONTEXT)).isNull();
        assertThat(second.getAttribute(SecurityConfig.EMPLOYEE_CONTEXT)).isSameAs(employee);
        assertThat(CartController.state(second)).isSameAs(cart);assertThat(cart.snapshot()).containsEntry(product,1);
        mvc.perform(get("/account").session(first)).andExpect(status().isOk());
        mvc.perform(get("/staff").session(first)).andExpect(status().isOk());
        mvc.perform(get("/staff").session(second)).andExpect(status().isOk());
        var fresh=new MockHttpSession();login(fresh,NEW);
        mvc.perform(get("/account").session(fresh)).andExpect(status().isOk());
        mvc.perform(get("/orders/not-owned").session(fresh)).andExpect(status().isNotFound());
    }
    @Test void authorization_revokedCustomer_publicPageStillAccessibleAndClearsStaleContext()throws Exception{
        var session=new MockHttpSession();login(session,OLD);
        jdbc.update("UPDATE customer SET active=0 WHERE id=?",customer);entities.clear();
        var page=mvc.perform(get("/").session(session)).andExpect(status().isOk()).andReturn();
        assertThat(session.getAttribute(SecurityConfig.CUSTOMER_CONTEXT)).isNull();
        String csrf=((CsrfToken)page.getRequest().getAttribute("_csrf")).getToken();
        mvc.perform(post("/cart/items").session(session).param("_csrf",csrf).param("productId",Long.toString(product))).andExpect(redirectedUrl("/cart"));
        mvc.perform(get("/account").session(session)).andExpect(redirectedUrlPattern("**/customer/login"));
    }
}
