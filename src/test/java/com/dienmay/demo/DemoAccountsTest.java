package com.dienmay.demo;

import com.dienmay.organization.entity.*;
import com.dienmay.organization.repository.*;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class DemoAccountsTest {
    @Test void demoCreatesAdminAndDeliveryStaffWithoutResettingExistingPasswords() {
        var employees = mock(EmployeeRepository.class);
        var roles = mock(RoleRepository.class);
        var branches = mock(BranchRepository.class);
        var passwords = new BCryptPasswordEncoder(4);
        var accounts = new DemoAccounts(employees, roles, branches, passwords);
        Branch hq = new Branch();
        ReflectionTestUtils.setField(hq, "id", 1L);
        when(branches.findByCode(anyString())).thenReturn(Optional.of(hq));
        when(roles.findByCode(anyString())).thenAnswer(inv -> {
            Role role = new Role();
            ReflectionTestUtils.setField(role, "code", (String) inv.getArgument(0));
            return Optional.of(role);
        });
        accounts.ensureAdmin();
        var records = ArgumentCaptor.forClass(Employee.class);
        verify(employees, times(1)).saveAndFlush(records.capture());
        var admin = records.getValue();
        assertThat(admin.getRole().getCode()).isEqualTo("ADMIN");
        assertThat(passwords.matches("Admin@123", admin.getPasswordHash())).isTrue();
        when(employees.findWithRoleAndBranchByUsername("admin")).thenReturn(Optional.of(admin));
        accounts.ensureAdmin();
        verify(employees, times(1)).saveAndFlush(any());
        accounts.ensureDeliveryStaff();
        verify(employees,times(2)).saveAndFlush(records.capture());
        var shipper=records.getValue();
        assertThat(shipper.getUsername()).isEqualTo("giaohang");
        assertThat(shipper.getRole().getCode()).isEqualTo("SHIPPER");
        assertThat(passwords.matches("GiaoHang@123",shipper.getPasswordHash())).isTrue();
        when(employees.findWithRoleAndBranchByUsername("giaohang")).thenReturn(Optional.of(shipper));
        accounts.ensureDeliveryStaff();verify(employees,times(2)).saveAndFlush(any());
    }
}
