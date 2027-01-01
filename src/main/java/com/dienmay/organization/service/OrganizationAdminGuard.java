package com.dienmay.organization.service;

import com.dienmay.auth.AppUserDetails;
import com.dienmay.organization.repository.*;
import com.dienmay.common.exception.BusinessException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.*;

@Component
public class OrganizationAdminGuard {
    private final RoleRepository roles;
    private final EmployeeRepository employees;
    public OrganizationAdminGuard(RoleRepository roles,EmployeeRepository employees){this.roles=roles;this.employees=employees;}
    @Transactional(propagation=Propagation.MANDATORY)
    public AppUserDetails lockAndValidate(){
        // Lock ordering: role ADMIN trước mọi branch/employee. READ_COMMITTED ở caller
        // để scalar query sau khi chờ mutex thấy transaction trước vừa commit.
        roles.lockAdminRole();
        return validate();
    }
    public AppUserDetails validate(){
        var auth=SecurityContextHolder.getContext().getAuthentication();
        if(auth==null||!(auth.getPrincipal() instanceof AppUserDetails user)
                ||!user.getAuthorities().stream().anyMatch(a->a.getAuthority().equals("ROLE_ADMIN"))
                ||!employees.matchesSession(user.getEmployeeId(),user.getBranchId(),"ROLE_ADMIN"))
            throw new AccessDeniedException("Chỉ ADMIN còn hiệu lực được quản trị tài khoản.");
        return user;
    }
    @Transactional(propagation=Propagation.MANDATORY)
    public void assertLoginAdminRemains(){
        if(employees.countLoginAdmins()<1)throw new BusinessException("Phải giữ ít nhất một ADMIN hoạt động tại chi nhánh hoạt động.");
    }
}
