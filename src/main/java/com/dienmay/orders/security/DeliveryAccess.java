package com.dienmay.orders.security;

import com.dienmay.organization.entity.Employee;
import com.dienmay.organization.repository.EmployeeRepository;
import com.dienmay.sales.security.SalesActor;
import org.springframework.security.access.AccessDeniedException;

/** Giao hàng nội bộ dùng hàng đợi chung các kho; chỉ đọc đơn đã xác nhận và đơn mình nhận. */
public final class DeliveryAccess {
    private DeliveryAccess() { }
    public static Employee validate(EmployeeRepository employees,SalesActor actor){
        if(employees==null||actor==null||actor.employeeId()==null||actor.branchId()==null||!actor.hasRole("SHIPPER"))throw denied();
        Employee employee=employees.findSalesActor(actor.employeeId()).orElseThrow(DeliveryAccess::denied);
        if(!employee.isActive()||!employee.getBranch().isActive()||!"SHIPPER".equals(employee.getRole().getCode())
                ||!actor.branchId().equals(employee.getBranch().getId()))throw denied();
        return employee;
    }
    private static AccessDeniedException denied(){return new AccessDeniedException("Chỉ nhân viên giao hàng đang hoạt động được thực hiện thao tác này.");}
}
