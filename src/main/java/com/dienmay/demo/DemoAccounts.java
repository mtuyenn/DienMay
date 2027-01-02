package com.dienmay.demo;

import com.dienmay.organization.entity.Branch;
import com.dienmay.organization.entity.Employee;
import com.dienmay.organization.repository.BranchRepository;
import com.dienmay.organization.repository.EmployeeRepository;
import com.dienmay.organization.repository.RoleRepository;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("demo & !prod & !dev & !test & !perf")
@Transactional
public class DemoAccounts {
    private final EmployeeRepository employees;
    private final RoleRepository roles;
    private final BranchRepository branches;
    private final PasswordEncoder passwords;

    public DemoAccounts(EmployeeRepository employees, RoleRepository roles, BranchRepository branches,
                        PasswordEncoder passwords) {
        this.employees = employees;
        this.roles = roles;
        this.branches = branches;
        this.passwords = passwords;
    }

    public void ensureAdmin() {
        create("admin", "Quản trị viên", "ADMIN", "Admin@123", branches.findByCode("HQ").orElseThrow());
    }
    public void ensureDeliveryStaff() {
        create("giaohang", "Nhân viên giao hàng mẫu", "SHIPPER", "GiaoHang@123", branches.findByCode("HQ").orElseThrow());
    }

    private void create(String username, String name, String role, String password, Branch branch) {
        // Không gán lại quyền hoặc đặt lại mật khẩu của tài khoản đã có.
        var existing = employees.findWithRoleAndBranchByUsername(username);
        if (existing.isPresent()) {
            Employee current = existing.get();
            if (!role.equals(current.getRole().getCode()) || !branch.getId().equals(current.getBranch().getId())) {
                throw new IllegalStateException("Trùng tên tài khoản mẫu khác vai trò hoặc chi nhánh: " + username);
            }
            return;
        }
        Employee employee = new Employee();
        employee.setUsername(username);
        employee.setFullName(name);
        employee.setRole(roles.findByCode(role).orElseThrow());
        employee.setBranch(branch);
        employee.setPasswordHash(passwords.encode(password));
        employees.saveAndFlush(employee);
    }
}
