package com.dienmay.orders;

import com.dienmay.auth.AppUserDetails;
import com.dienmay.config.SecurityConfig;
import com.dienmay.orders.dto.*;
import com.dienmay.orders.entity.*;
import com.dienmay.orders.security.CustomerActor;
import com.dienmay.orders.service.*;
import com.dienmay.organization.repository.EmployeeRepository;
import com.dienmay.sales.security.SalesActor;
import com.dienmay.support.MySqlIntegrationTestBase;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

@AutoConfigureMockMvc
class DeliveryWorkflowIT extends MySqlIntegrationTestBase {
    @Autowired JdbcTemplate jdbc;@Autowired StaffOrderService staff;@Autowired OrderPlacementService placement;
    @Autowired OrderLifecycleService lifecycle;@Autowired DeliveryQueryService deliveries;
    @Autowired EmployeeRepository employees;@Autowired PasswordEncoder passwords;@Autowired MockMvc mvc;
    String prefix;long branch,customer,product,category,brand,manager,driver,otherDriver;
    SalesActor admin,shipper,other;List<String> tokens=new ArrayList<>();
    @BeforeEach void fixture(){
        prefix="DV"+UUID.randomUUID().toString().replace("-","").substring(0,12);
        jdbc.update("INSERT INTO branch(code,name,address) VALUES (?,?,?)",prefix,prefix,"Kho Hà Nội");branch=id("SELECT id FROM branch WHERE code=?",prefix);
        manager=employee("admin","ADMIN");driver=employee("ship","SHIPPER");otherDriver=employee("other","SHIPPER");
        admin=new SalesActor(manager,branch,Set.of("ROLE_ADMIN"));shipper=new SalesActor(driver,branch,Set.of("ROLE_SHIPPER"));other=new SalesActor(otherDriver,branch,Set.of("ROLE_SHIPPER"));
        jdbc.update("INSERT INTO customer(email,password_hash,full_name,phone) VALUES (?,'hash','Khách giao hàng',?)",prefix.toLowerCase()+"@example.test","09"+String.format("%08d",Math.floorMod(UUID.randomUUID().getMostSignificantBits(),100000000)));
        customer=id("SELECT id FROM customer WHERE email=?",prefix.toLowerCase()+"@example.test");
        jdbc.update("INSERT INTO category(name) VALUES (?)",prefix);category=id("SELECT id FROM category WHERE name=?",prefix);
        jdbc.update("INSERT INTO brand(name) VALUES (?)",prefix);brand=id("SELECT id FROM brand WHERE name=?",prefix);
        jdbc.update("INSERT INTO product(category_id,brand_id,sku,name,price,tracks_serial,warranty_months) VALUES (?,?,?, ?,100000,0,12)",category,brand,prefix,prefix);
        product=id("SELECT id FROM product WHERE sku=?",prefix);jdbc.update("INSERT INTO stock_quantity(branch_id,product_id,quantity,reserved_qty) VALUES (?,?,10,0)",branch,product);
    }
    long employee(String suffix,String role){String username=prefix+suffix;jdbc.update("INSERT INTO employee(branch_id,role_id,username,password_hash,full_name) SELECT ?,id,?,?,? FROM role WHERE code=?",branch,username,passwords.encode("Delivery@123"),"Nhân viên "+suffix,role);return id("SELECT id FROM employee WHERE username=?",username);}
    long id(String sql,Object... args){return jdbc.queryForObject(sql,Long.class,args);}
    long version(long order){return id("SELECT version FROM orders WHERE id=?",order);}
    OrderView order(OrderPaymentMethod payment){String token=UUID.randomUUID().toString();tokens.add(token);var order=placement.place(new PlaceOrderRequest(token,branch,DeliveryType.DELIVERY,payment,"Khách nhận hàng","0901234567","12 Nguyễn Tri Phương, Phường Ba Đình, Thành phố Hà Nội",null,List.of(new OrderLineRequest(product,1))),new CustomerActor(customer));if(payment==OrderPaymentMethod.ONLINE)lifecycle.pay(order.code(),new CustomerActor(customer));return order;}
    void confirm(OrderView order){staff.change(order.id(),version(order.id()),OrderStatus.CONFIRMED,null,null,admin);}
    MockHttpSession session(long employee){var principal=new AppUserDetails(employees.findSalesActor(employee).orElseThrow());var session=new MockHttpSession();session.setAttribute(SecurityConfig.EMPLOYEE_CONTEXT,new SecurityContextImpl(UsernamePasswordAuthenticationToken.authenticated(principal,null,principal.getAuthorities())));return session;}

    @Test void confirmedQueueClaimAndCodCompletionAreConnectedAndIdempotent(){
        var order=order(OrderPaymentMethod.COD);assertThat(deliveries.search("waiting",0,shipper).getContent()).noneMatch(o->o.id().equals(order.id()));
        confirm(order);assertThat(deliveries.search("waiting",0,shipper).getContent()).anyMatch(o->o.id().equals(order.id()));
        long previous=version(order.id());staff.claimDelivery(order.id(),previous,shipper);staff.claimDelivery(order.id(),previous,shipper);
        assertThat(deliveries.search("mine",0,shipper).getContent()).extracting(DeliveryOrder::id).contains(order.id());
        assertThatThrownBy(()->deliveries.detail(order.id(),other)).isInstanceOf(com.dienmay.common.exception.ResourceNotFoundException.class);
        assertThatThrownBy(()->staff.completeDelivery(order.id(),version(order.id()),new BigDecimal("100000"),other)).isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        long invoice=staff.completeDelivery(order.id(),version(order.id()),new BigDecimal("120000"),shipper);
        assertThat(staff.completeDelivery(order.id(),0L,new BigDecimal("120000"),shipper)).isEqualTo(invoice);
        assertThat(id("SELECT COUNT(*) FROM invoice WHERE order_id=? AND cashier_id=?",order.id(),driver)).isEqualTo(1);
        assertThat(id("SELECT COUNT(*) FROM payment WHERE invoice_id=? AND amount=100000 AND cash_received=120000 AND change_given=20000",invoice)).isEqualTo(1);
        assertThat(id("SELECT quantity FROM stock_quantity WHERE branch_id=? AND product_id=?",branch,product)).isEqualTo(9);
        assertThat(id("SELECT reserved_qty FROM stock_quantity WHERE branch_id=? AND product_id=?",branch,product)).isZero();
        assertThat(id("SELECT SUM(points) FROM loyalty_entry WHERE customer_id=?",customer)).isEqualTo(100);
        assertThat(id("SELECT COUNT(*) FROM order_status_history WHERE order_id=? AND to_status='COMPLETED' AND actor_id=?",order.id(),driver)).isEqualTo(1);
        assertThat(deliveries.search("history",0,shipper).getContent()).extracting(DeliveryOrder::id).contains(order.id());
    }
    @Test void onlineCompletionDoesNotCollectAgain(){
        var order=order(OrderPaymentMethod.ONLINE);confirm(order);staff.claimDelivery(order.id(),version(order.id()),shipper);
        assertThatThrownBy(()->staff.completeDelivery(order.id(),version(order.id()),BigDecimal.ONE,shipper)).hasMessageContaining("không nhận thêm");
        long invoice=staff.completeDelivery(order.id(),version(order.id()),null,shipper);
        assertThat(id("SELECT COUNT(*) FROM payment WHERE invoice_id=? AND method='ONLINE' AND cash_received IS NULL",invoice)).isEqualTo(1);
    }
    @Test void insufficientCashRollsBackAndStaleOrCancelledOrdersCannotComplete(){
        var order=order(OrderPaymentMethod.COD);confirm(order);staff.claimDelivery(order.id(),version(order.id()),shipper);
        assertThatThrownBy(()->staff.completeDelivery(order.id(),version(order.id()),new BigDecimal("99999"),shipper)).hasMessageContaining("Tiền mặt");
        assertThat(id("SELECT COUNT(*) FROM invoice WHERE order_id=?",order.id())).isZero();assertThat(id("SELECT COUNT(*) FROM loyalty_entry WHERE customer_id=?",customer)).isZero();
        assertThat(id("SELECT reserved_qty FROM stock_quantity WHERE branch_id=? AND product_id=?",branch,product)).isEqualTo(1);
        assertThatThrownBy(()->staff.completeDelivery(order.id(),0L,new BigDecimal("100000"),shipper)).hasMessageContaining("đã được cập nhật");
        staff.change(order.id(),version(order.id()),OrderStatus.CANCELLED,"Khách hủy",null,admin);
        assertThatThrownBy(()->staff.completeDelivery(order.id(),version(order.id()),new BigDecimal("100000"),shipper)).hasMessageContaining("đang giao");
    }
    @Test void twoShippersCannotClaimTheSameOrder()throws Exception{
        var order=order(OrderPaymentMethod.COD);confirm(order);long version=version(order.id());
        var pool=Executors.newFixedThreadPool(2);var barrier=new CyclicBarrier(2);
        try{var futures=new ArrayList<Future<Boolean>>();for(var actor:List.of(shipper,other))futures.add(pool.submit(()->{barrier.await(10,TimeUnit.SECONDS);try{staff.claimDelivery(order.id(),version,actor);return true;}catch(com.dienmay.common.exception.BusinessException error){return false;}}));
            int count=0;for(var result:futures)if(result.get(20,TimeUnit.SECONDS))count++;assertThat(count).isEqualTo(1);
            assertThat(id("SELECT COUNT(*) FROM order_status_history WHERE order_id=? AND to_status='SHIPPING'",order.id())).isEqualTo(1);
        }finally{pool.shutdownNow();}
    }
    @Test void adminCannotShipOrCompleteAndUnconfirmedOrdersCannotBeClaimed(){
        var order=order(OrderPaymentMethod.COD);
        assertThatThrownBy(()->staff.claimDelivery(order.id(),version(order.id()),shipper)).hasMessageContaining("admin xác nhận");
        assertThatThrownBy(()->staff.claimDelivery(order.id(),version(order.id()),admin)).isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        confirm(order);
        for(var status:List.of(OrderStatus.SHIPPING,OrderStatus.COMPLETED))assertThatThrownBy(()->staff.change(order.id(),version(order.id()),status,null,new BigDecimal("100000"),admin)).hasMessageContaining("Nhân viên giao hàng");
        jdbc.update("UPDATE orders SET status='SHIPPING',shipping_carrier='Hãng cũ',tracking_code='OLD-123' WHERE id=?",order.id());
        staff.claimDelivery(order.id(),version(order.id()),shipper);assertThat(deliveries.detail(order.id(),shipper).trackingCode()).isEqualTo("OLD-123");
    }
    @Test void deliveryPagesRenderAndSecurityProtectsBothDirections()throws Exception{
        var order=order(OrderPaymentMethod.COD);confirm(order);
        mvc.perform(get("/delivery").session(session(driver))).andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString(order.code())));
        mvc.perform(get("/delivery/"+order.id()).session(session(driver))).andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("Nhận giao đơn này")));
        mvc.perform(get("/delivery").session(session(manager))).andExpect(status().isForbidden());
        for(String path:List.of("/staff/orders","/admin","/inventory/stock","/pos/invoices"))mvc.perform(get(path).session(session(driver))).andExpect(status().isForbidden());
        mvc.perform(post("/delivery/"+order.id()+"/claim").session(session(driver)).param("version",String.valueOf(version(order.id())))).andExpect(status().isForbidden());
        mvc.perform(post("/delivery/"+order.id()+"/claim").session(session(driver)).with(csrf()).param("version",String.valueOf(version(order.id())))).andExpect(redirectedUrl("/delivery?tab=mine"));
        mvc.perform(get("/delivery/"+order.id()).session(session(driver))).andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("cashReceived")));
        mvc.perform(post("/delivery/"+order.id()+"/complete").session(session(driver)).with(csrf()).param("version",String.valueOf(version(order.id()))).param("cashReceived","100000")).andExpect(flash().attributeExists("error"));
        mvc.perform(post("/delivery/"+order.id()+"/complete").session(session(driver)).with(csrf()).param("version",String.valueOf(version(order.id()))).param("cashReceived","100000").param("delivered","true")).andExpect(redirectedUrl("/delivery?tab=history")).andExpect(flash().attributeExists("success"));
        mvc.perform(get("/delivery?tab=history").session(session(driver))).andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString(order.code())));
    }
    @Test void shipperLoginRedirectsToDeliveryAndRevokedSessionsCannotMutate()throws Exception{
        mvc.perform(post("/login").with(csrf()).param("username",prefix+"ship").param("password","Delivery@123")).andExpect(redirectedUrl("/delivery"));
        var order=order(OrderPaymentMethod.COD);confirm(order);var session=session(driver);
        jdbc.update("UPDATE employee SET active=0 WHERE id=?",driver);
        mvc.perform(post("/delivery/"+order.id()+"/claim").session(session).with(csrf()).param("version",String.valueOf(version(order.id())))).andExpect(status().isForbidden());
        assertThatThrownBy(()->staff.claimDelivery(order.id(),version(order.id()),shipper)).isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        assertThat(id("SELECT COUNT(*) FROM orders WHERE id=? AND delivery_employee_id IS NULL",order.id())).isEqualTo(1);
    }
    @AfterEach void cleanup(){
        jdbc.update("DELETE FROM loyalty_entry WHERE customer_id=?",customer);
        jdbc.update("DELETE p FROM payment p JOIN invoice i ON i.id=p.invoice_id WHERE i.branch_id=?",branch);
        jdbc.update("DELETE w FROM warranty w JOIN invoice_item t ON t.id=w.invoice_item_id JOIN invoice i ON i.id=t.invoice_id WHERE i.branch_id=?",branch);
        jdbc.update("DELETE t FROM invoice_item t JOIN invoice i ON i.id=t.invoice_id WHERE i.branch_id=?",branch);jdbc.update("DELETE FROM invoice WHERE branch_id=?",branch);
        jdbc.update("DELETE p FROM order_payment p JOIN orders o ON o.id=p.order_id WHERE o.branch_id=?",branch);
        jdbc.update("DELETE h FROM order_status_history h JOIN orders o ON o.id=h.order_id WHERE o.branch_id=?",branch);
        jdbc.update("DELETE t FROM order_item t JOIN orders o ON o.id=t.order_id WHERE o.branch_id=?",branch);jdbc.update("DELETE FROM orders WHERE branch_id=?",branch);
        for(String token:tokens)jdbc.update("DELETE FROM order_placement_guard WHERE place_token=?",token);tokens.clear();
        jdbc.update("DELETE FROM stock_movement WHERE product_id=?",product);jdbc.update("DELETE FROM stock_quantity WHERE product_id=?",product);
        jdbc.update("DELETE FROM product WHERE id=?",product);jdbc.update("DELETE FROM category WHERE id=?",category);jdbc.update("DELETE FROM brand WHERE id=?",brand);
        jdbc.update("DELETE FROM employee WHERE branch_id=?",branch);jdbc.update("DELETE FROM branch WHERE id=?",branch);jdbc.update("DELETE FROM customer WHERE id=?",customer);
    }
}
