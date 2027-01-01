package com.dienmay.customer.auth;

import com.dienmay.customer.entity.Customer;
import com.dienmay.customer.repository.CustomerRepository;
import com.dienmay.customer.service.CustomerService;
import org.springframework.security.core.userdetails.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Optional;

@Service
public class CustomerUserDetailsService implements UserDetailsService {
    private final CustomerRepository customers;

    public CustomerUserDetailsService(CustomerRepository customers) {
        this.customers = customers;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String identifier) {
        String raw = identifier == null ? "" : identifier.strip();
        Optional<Customer> found;
        String digits = raw.startsWith("+84") ? "0" + raw.substring(3) : raw;
        if (digits.matches("0[35789][0-9]{8}")) {
            found = customers.findByPhone(digits);
        } else {
            found = customers.findByEmail(CustomerService.email(raw));
        }
        return new CustomerUserDetails(found.orElseThrow(
                () -> new UsernameNotFoundException("Số điện thoại, Email hoặc mật khẩu không đúng.")));
    }
}
