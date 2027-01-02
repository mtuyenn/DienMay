package com.dienmay.orders.service;

import com.dienmay.orders.dto.DeliveryOrder;
import com.dienmay.orders.entity.*;
import com.dienmay.orders.repository.*;
import com.dienmay.orders.security.DeliveryAccess;
import com.dienmay.organization.repository.EmployeeRepository;
import com.dienmay.sales.security.SalesActor;
import com.dienmay.common.exception.ResourceNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service @Transactional(readOnly=true)
public class DeliveryQueryService {
    private final OrderRepository orders;private final OrderItemRepository items;private final EmployeeRepository employees;
    public DeliveryQueryService(OrderRepository orders,OrderItemRepository items,EmployeeRepository employees){this.orders=orders;this.items=items;this.employees=employees;}
    public Page<DeliveryOrder> search(String tab,int page,SalesActor actor){
        var employee=DeliveryAccess.validate(employees,actor);
        return orders.searchDelivery(employee.getId(),tab(tab),com.dienmay.common.pagination.PageRequestFactory.of(Math.max(0,page),12)).map(o->view(o,false));
    }
    public DeliveryOrder detail(Long id,SalesActor actor){
        var employee=DeliveryAccess.validate(employees,actor);
        var order=orders.findById(id).orElseThrow(DeliveryQueryService::missing);
        boolean waiting=order.getDeliveryEmployeeId()==null&&(order.getStatus()==OrderStatus.CONFIRMED||order.getStatus()==OrderStatus.SHIPPING);
        if(order.getDeliveryType()!=DeliveryType.DELIVERY||(!waiting&&!employee.getId().equals(order.getDeliveryEmployeeId())))throw missing();
        return view(order,true);
    }
    public static String tab(String value){return List.of("waiting","mine","history").contains(value==null?"":value)?value:"waiting";}
    private DeliveryOrder view(CustomerOrder o,boolean withItems){return new DeliveryOrder(o.getId(),o.getCode(),o.getStatus(),o.getVersion(),o.getBranch().getName(),o.getBranch().getAddress(),o.getReceiverName(),o.getReceiverPhone(),o.getDeliveryAddress(),o.getNote(),o.getPaymentMethod(),o.getTotalAmount(),o.getTrackingCode(),o.getDeliveryEmployeeId()!=null,withItems?items.findAllByOrderIdOrderByIdAsc(o.getId()).stream().map(i->new DeliveryOrder.Line(i.getProduct().getName(),i.getQuantity())).toList():List.of());}
    private static ResourceNotFoundException missing(){return new ResourceNotFoundException("Không tìm thấy đơn giao hàng trong danh sách của bạn.");}
}
