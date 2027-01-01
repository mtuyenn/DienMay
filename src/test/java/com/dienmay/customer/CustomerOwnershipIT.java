package com.dienmay.customer;

import com.dienmay.customer.dto.RegistrationForm;
import com.dienmay.customer.service.CustomerService;
import com.dienmay.common.exception.BusinessException;
import com.dienmay.support.MySqlIntegrationTestBase;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;

@Transactional
class CustomerOwnershipIT extends MySqlIntegrationTestBase {
    @Autowired CustomerService customers;
    @Autowired JdbcTemplate jdbc;
    String phone,email;
    long id;
    @BeforeEach void fixture(){
        phone="09"+String.format("%08d",Math.floorMod(UUID.randomUUID().getMostSignificantBits(),100000000));
        email="ownership-"+UUID.randomUUID()+"@guest.dienmaynhatnam.local";
        jdbc.update("INSERT INTO customer(email,phone,password_hash,full_name) VALUES (?,?,'original-hash','Original Guest')",email,phone);
        id=jdbc.queryForObject("SELECT id FROM customer WHERE email=?",Long.class,email);
    }
    @Test void register_existingGuestPhone_rejectsWithoutChangingStoredIdentity(){
        var form=new RegistrationForm();form.setFullName("Different Person");form.setEmail("new-"+UUID.randomUUID()+"@example.test");form.setPhone(phone);form.setPassword("TestOnly@123");form.setConfirmPassword("TestOnly@123");
        assertThatThrownBy(()->customers.register(form)).isInstanceOf(BusinessException.class);
        assertThat(jdbc.queryForObject("SELECT email FROM customer WHERE id=?",String.class,id)).isEqualTo(email);
        assertThat(jdbc.queryForObject("SELECT password_hash FROM customer WHERE id=?",String.class,id)).isEqualTo("original-hash");
    }
    @Test void guestCheckout_existingPhone_rejectsInsteadOfReturningStoredOwnerId(){
        assertThatThrownBy(()->customers.findOrCreateGuest("Different Person",phone,null)).isInstanceOf(BusinessException.class);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM customer WHERE phone=?",Long.class,phone)).isEqualTo(1);
    }
}
