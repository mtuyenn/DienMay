package com.dienmay.orders.service;

import com.dienmay.customer.service.CustomerService;
import com.dienmay.orders.dto.OrderView;
import com.dienmay.orders.dto.PlaceOrderRequest;
import com.dienmay.orders.security.CustomerActor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Create the guest identity and order atomically; failed checkout must not claim the phone. */
@Service
public class GuestOrderPlacementService {
    private final CustomerService customers;
    private final OrderPlacementService placement;
    public GuestOrderPlacementService(CustomerService customers,OrderPlacementService placement){
        this.customers=customers;this.placement=placement;
    }
    public record Result(OrderView order,Long customerId) { }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Result place(PlaceOrderRequest request,Long sessionOwner){
        // sessionOwner comes only from a successful submission of this same draft token.
        // OrderPlacementService still checks owner and request hash for idempotent retries.
        Long owner=sessionOwner!=null?sessionOwner:customers.findOrCreateGuest(request.receiverName(),request.receiverPhone(),request.deliveryAddress());
        return new Result(placement.place(request,new CustomerActor(owner)),owner);
    }
}
