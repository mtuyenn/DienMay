package com.dienmay.sales;

import com.dienmay.common.exception.ResourceNotFoundException;
import com.dienmay.organization.entity.*;
import com.dienmay.organization.repository.EmployeeRepository;
import com.dienmay.sales.security.SalesAccess;
import com.dienmay.sales.security.SalesActor;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class SalesAccessTest {
    private final EmployeeRepository employees = mock(EmployeeRepository.class);
    private final SalesAccess access = new SalesAccess(employees);

    private SalesActor account(String code) {
        Branch branch = new Branch();
        ReflectionTestUtils.setField(branch, "id", 1L);
        Role role = new Role();
        ReflectionTestUtils.setField(role, "code", code);
        Employee employee = new Employee();
        employee.setRole(role);
        employee.setBranch(branch);
        when(employees.findSalesActor(7L)).thenReturn(Optional.of(employee));
        return new SalesActor(7L, 1L, Set.of("ROLE_" + code));
    }

    @Test void staffRoleDenied() {
        var staff = account("STAFF");
        assertThatThrownBy(() -> access.validate(staff)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> access.requireAdmin(staff)).isInstanceOf(AccessDeniedException.class);
    }

    @Test void adminCanApproveOtherBranches() {
        var employee = access.requireAdmin(account("ADMIN"));
        access.requireBranch(employee, 2L);
        assertThat(access.filterBranch(employee, null)).isNull();
    }

    @Test void warehouseAndStaleSessionsCannotSell() {
        var warehouse = account("WAREHOUSE");
        assertThatThrownBy(() -> access.validate(warehouse)).isInstanceOf(AccessDeniedException.class);
        account("STAFF");
        var stale = new SalesActor(7L, 1L, Set.of("ROLE_ADMIN"));
        assertThatThrownBy(() -> access.validate(stale)).isInstanceOf(AccessDeniedException.class);
        var wrongBranch = new SalesActor(7L, 2L, Set.of("ROLE_STAFF"));
        assertThatThrownBy(() -> access.validate(wrongBranch)).isInstanceOf(AccessDeniedException.class);
    }
}
