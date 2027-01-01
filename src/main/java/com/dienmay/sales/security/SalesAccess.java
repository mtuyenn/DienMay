package com.dienmay.sales.security;

import com.dienmay.common.exception.ResourceNotFoundException;
import com.dienmay.organization.entity.Employee;
import com.dienmay.organization.repository.EmployeeRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

/** Phạm vi dùng chung cho đơn, hóa đơn, phiếu trả, bảo hành và trả góp. */
@Component
public class SalesAccess {
    private final EmployeeRepository employees;

    public SalesAccess(EmployeeRepository employees) {
        this.employees = employees;
    }

    public Employee validate(SalesActor actor) {
        if (actor == null || actor.employeeId() == null || actor.branchId() == null) throw denied();
        Employee employee = employees.findSalesActor(actor.employeeId()).orElseThrow(this::denied);
        String role = employee.getRole().getCode();
        if (!employee.isActive() || !employee.getBranch().isActive()
                || !actor.branchId().equals(employee.getBranch().getId())
                || !"ADMIN".equals(role) || !actor.hasRole(role)) {
            throw denied();
        }
        return employee;
    }

    public Employee requireAdmin(SalesActor actor) {
        Employee employee = validate(actor);
        if (!isAdmin(employee)) throw denied();
        return employee;
    }

    public Long filterBranch(Employee employee, Long requested) {
        return isAdmin(employee) ? requested : employee.getBranch().getId();
    }

    public void requireBranch(Employee employee, Long branchId) {
        if (!isAdmin(employee) && !employee.getBranch().getId().equals(branchId)) {
            throw new ResourceNotFoundException("Không tìm thấy dữ liệu trong chi nhánh.");
        }
    }

    private boolean isAdmin(Employee employee) {
        return "ADMIN".equals(employee.getRole().getCode());
    }

    private AccessDeniedException denied() {
        return new AccessDeniedException("Tài khoản không có quyền thực hiện thao tác này.");
    }
}
