package com.dienmay.loyalty;

import com.dienmay.common.exception.BusinessException;
import com.dienmay.loyalty.service.LoyaltyService;
import com.dienmay.orders.dto.*;
import com.dienmay.orders.entity.*;
import com.dienmay.orders.repository.OrderStatusHistoryRepository;
import com.dienmay.orders.security.CustomerActor;
import com.dienmay.orders.service.*;
import com.dienmay.sales.dto.ReturnForm;
import com.dienmay.sales.security.SalesActor;
import com.dienmay.sales.service.ReturnService;
import com.dienmay.support.MySqlIntegrationTestBase;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class LoyaltyWorkflowIT extends MySqlIntegrationTestBase {
    @Autowired JdbcTemplate jdbc;
    @Autowired LoyaltyService loyalty;
    @Autowired OrderPlacementService placement;
    @Autowired StaffOrderService staff;
    @Autowired OrderLifecycleService lifecycle;
    @Autowired ReturnService returns;
    @Autowired PlatformTransactionManager transactions;
    @MockitoSpyBean OrderStatusHistoryRepository histories;
    String prefix;
    long customer,otherCustomer,branch,employee,category,brand,product,reward;
    final List<String> tokens=new ArrayList<>();
    SalesActor admin;

    @BeforeEach void fixture(){
        prefix="LP"+UUID.randomUUID().toString().replace("-","").substring(0,12);
        customer=customer("a");otherCustomer=customer("b");
        jdbc.update("INSERT INTO branch(code,name) VALUES (?,?)",prefix,prefix);branch=id("SELECT id FROM branch WHERE code=?",prefix);
        jdbc.update("INSERT INTO employee(branch_id,role_id,username,password_hash,full_name) SELECT ?,id,?,'hash',? FROM role WHERE code='ADMIN'",branch,prefix,prefix);
        employee=id("SELECT id FROM employee WHERE username=?",prefix);admin=new SalesActor(employee,branch,Set.of("ROLE_ADMIN"));
        jdbc.update("INSERT INTO category(name) VALUES (?)",prefix);category=id("SELECT id FROM category WHERE name=?",prefix);
        jdbc.update("INSERT INTO brand(name) VALUES (?)",prefix);brand=id("SELECT id FROM brand WHERE name=?",prefix);
        jdbc.update("INSERT INTO product(category_id,brand_id,sku,name,price,tracks_serial) VALUES (?,?,?, ?,600999,0)",category,brand,prefix,prefix);
        product=id("SELECT id FROM product WHERE sku=?",prefix);
        jdbc.update("INSERT INTO stock_quantity(branch_id,product_id,quantity,reserved_qty) VALUES (?,?,20,0)",branch,product);
        jdbc.update("INSERT INTO loyalty_reward(code,name,description,icon,points_cost,reference_value,stock) VALUES (?,?,'Quà thử','redeem',1000,25000,1)",prefix,prefix);
        reward=id("SELECT id FROM loyalty_reward WHERE code=?",prefix);
    }
    long customer(String suffix){
        String email=(prefix+suffix).toLowerCase(Locale.ROOT)+"@example.test",phone="09"+String.format("%08d",Math.floorMod(UUID.randomUUID().getMostSignificantBits(),100000000));
        jdbc.update("INSERT INTO customer(email,phone,password_hash,full_name) VALUES (?,?,'hash',?)",email,phone,prefix+suffix);
        return id("SELECT id FROM customer WHERE email=?",email);
    }
    long id(String sql,Object...args){return jdbc.queryForObject(sql,Long.class,args);}
    void credit(long owner,long invoice,String amount){new TransactionTemplate(transactions).executeWithoutResult(tx->loyalty.earn(owner,invoice,new BigDecimal(amount),"TEST"));}
    OrderView order(int quantity){
        String token=UUID.randomUUID().toString();tokens.add(token);
        return placement.place(new PlaceOrderRequest(token,branch,DeliveryType.DELIVERY,OrderPaymentMethod.COD,"Khách thử","0912345678","123 Hà Nội",null,List.of(new OrderLineRequest(product,quantity))),new CustomerActor(customer));
    }
    Long change(long orderId,OrderStatus status,BigDecimal cash){return staff.change(orderId,id("SELECT version FROM orders WHERE id=?",orderId),status,"Kiểm thử",cash,admin);}
    long complete(OrderView order){change(order.id(),OrderStatus.CONFIRMED,null);change(order.id(),OrderStatus.SHIPPING,null);return change(order.id(),OrderStatus.COMPLETED,order.totalAmount());}
    ReturnForm returnForm(long invoiceId){
        long lineId=id("SELECT id FROM invoice_item WHERE invoice_id=?",invoiceId);
        var line=new ReturnForm.Line();line.setInvoiceItemId(lineId);line.setQuantity(1);
        line.setExpectedReturnedQuantity((int)id("SELECT COALESCE(SUM(quantity),0) FROM sales_return_item WHERE invoice_item_id=?",lineId));
        var form=new ReturnForm();form.setReason("Trả hàng thử");form.setLines(List.of(line));return form;
    }

    @Test void completedOrderEarnsOnceAndMultiplePartialReturnsUseCumulativeRounding(){
        var order=order(2);assertThat(loyalty.balance(customer)).isZero();
        long invoice=complete(order);assertThat(loyalty.balance(customer)).isEqualTo(1201);
        credit(customer,invoice,"1201998");assertThat(loyalty.balance(customer)).isEqualTo(1201);
        assertThatThrownBy(()->change(order.id(),OrderStatus.COMPLETED,order.totalAmount())).isInstanceOf(BusinessException.class);
        returns.returnItems(invoice,returnForm(invoice),admin);assertThat(loyalty.balance(customer)).isEqualTo(600);
        returns.returnItems(invoice,returnForm(invoice),admin);assertThat(loyalty.balance(customer)).isZero();
        assertThat(id("SELECT COUNT(*) FROM loyalty_entry WHERE customer_id=? AND kind='EARN'",customer)).isEqualTo(1);
        assertThat(id("SELECT COUNT(*) FROM loyalty_entry WHERE customer_id=? AND kind='REFUND'",customer)).isEqualTo(2);
    }

    @Test void cancelledOrderDoesNotEarnAndFailureAfterAwardRollsBackPointsAndInvoice(){
        var cancelled=order(1);lifecycle.cancel(cancelled.code(),"Không mua nữa",new CustomerActor(customer));
        assertThat(loyalty.balance(customer)).isZero();
        var order=order(1);change(order.id(),OrderStatus.CONFIRMED,null);change(order.id(),OrderStatus.SHIPPING,null);
        doThrow(new BusinessException("Lỗi ghi lịch sử sau tích điểm")).when(histories).save(any());
        assertThatThrownBy(()->change(order.id(),OrderStatus.COMPLETED,order.totalAmount())).hasMessageContaining("sau tích điểm");
        reset(histories);
        assertThat(loyalty.balance(customer)).isZero();assertThat(id("SELECT COUNT(*) FROM invoice WHERE order_id=?",order.id())).isZero();
        assertThat(jdbc.queryForObject("SELECT status FROM orders WHERE id=?",String.class,order.id())).isEqualTo("SHIPPING");
    }

    @Test void redemptionReplayAndCancelAreIdempotentAndAnotherCustomerCannotCancel(){
        credit(customer,customer,"1000000");String token=UUID.randomUUID().toString();
        long redemption=loyalty.redeem(customer,reward,token);
        assertThat(loyalty.redeem(customer,reward,token)).isEqualTo(redemption);
        assertThat(loyalty.balance(customer)).isZero();assertThat(id("SELECT stock FROM loyalty_reward WHERE id=?",reward)).isZero();
        assertThatThrownBy(()->loyalty.cancel(otherCustomer,redemption)).isInstanceOf(com.dienmay.common.exception.ResourceNotFoundException.class);
        loyalty.cancel(customer,redemption);loyalty.cancel(customer,redemption);
        assertThat(loyalty.balance(customer)).isEqualTo(1000);assertThat(id("SELECT stock FROM loyalty_reward WHERE id=?",reward)).isEqualTo(1);
        assertThat(id("SELECT COUNT(*) FROM loyalty_entry WHERE customer_id=? AND kind='CANCEL'",customer)).isEqualTo(1);
    }

    @Test void concurrentRedemptionsNeverOverspendPointsOrTheLastGift()throws Exception{
        credit(customer,customer,"1000000");credit(otherCustomer,otherCustomer,"1000000");
        var pool=Executors.newFixedThreadPool(2);var barrier=new CyclicBarrier(2);
        try{
            var tasks=List.of(customer,otherCustomer).stream().map(owner->pool.submit(()->{
                barrier.await(10,TimeUnit.SECONDS);
                try{loyalty.redeem(owner,reward,UUID.randomUUID().toString());return true;}catch(BusinessException error){return false;}
            })).toList();
            int successes=0;for(var task:tasks)if(task.get(20,TimeUnit.SECONDS))successes++;
            assertThat(successes).isEqualTo(1);assertThat(id("SELECT stock FROM loyalty_reward WHERE id=?",reward)).isZero();
            assertThat(loyalty.balance(customer)+loyalty.balance(otherCustomer)).isEqualTo(1000);
            assertThat(id("SELECT COUNT(*) FROM loyalty_redemption WHERE reward_id=?",reward)).isEqualTo(1);
        }finally{pool.shutdownNow();}
    }

    @Test void concurrentRequestsBySameCustomerCannotSpendTheSamePointsTwice()throws Exception{
        credit(customer,customer,"1000000");loyalty.restock(reward,1,admin);
        var pool=Executors.newFixedThreadPool(2);var barrier=new CyclicBarrier(2);
        try{
            var tasks=new ArrayList<Future<Boolean>>();
            for(int i=0;i<2;i++)tasks.add(pool.submit(()->{barrier.await(10,TimeUnit.SECONDS);try{loyalty.redeem(customer,reward,UUID.randomUUID().toString());return true;}catch(BusinessException error){return false;}}));
            int successes=0;for(var task:tasks)if(task.get(20,TimeUnit.SECONDS))successes++;
            assertThat(successes).isEqualTo(1);assertThat(loyalty.balance(customer)).isZero();assertThat(id("SELECT stock FROM loyalty_reward WHERE id=?",reward)).isEqualTo(1);
        }finally{pool.shutdownNow();}
    }

    @Test void returningAlreadyRedeemedPointsCreatesDebtAndCancellingPendingGiftRestoresIt(){
        var order=order(2);long invoice=complete(order);
        long redemption=loyalty.redeem(customer,reward,UUID.randomUUID().toString());assertThat(loyalty.balance(customer)).isEqualTo(201);
        returns.returnItems(invoice,returnForm(invoice),admin);assertThat(loyalty.balance(customer)).isEqualTo(-400);
        assertThatThrownBy(()->loyalty.process(redemption,"fulfill",admin)).hasMessageContaining("thiếu điểm");
        assertThatThrownBy(()->loyalty.redeem(customer,reward,UUID.randomUUID().toString())).isInstanceOf(BusinessException.class);
        loyalty.process(redemption,"cancel",admin);assertThat(loyalty.balance(customer)).isEqualTo(600);
    }

    @Test void fulfillmentIsFinalAndUnauthorizedStockChangesAreDenied(){
        credit(customer,customer,"1000000");long redemption=loyalty.redeem(customer,reward,UUID.randomUUID().toString());
        loyalty.process(redemption,"fulfill",admin);loyalty.process(redemption,"fulfill",admin);
        assertThatThrownBy(()->loyalty.cancel(customer,redemption)).hasMessageContaining("đã giao");
        assertThatThrownBy(()->loyalty.restock(reward,1,null)).isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        assertThat(loyalty.balance(customer)).isZero();
    }

    com.dienmay.loyalty.dto.RewardDeliveryForm delivery(){
        var form=new com.dienmay.loyalty.dto.RewardDeliveryForm();form.setDeliveryMethod("DELIVERY");form.setReceiverName("Người nhận quà");
        form.setReceiverPhone("+84912345678");form.setDeliveryAddress("123 Đường mẫu, Hà Nội");return form;
    }
    @Test void deliverySnapshotsContactAndFreeShippingAndRejectsChangedReplay(){
        credit(customer,customer,"1000000");var form=delivery();String token=UUID.randomUUID().toString();
        long redemption=loyalty.redeem(customer,reward,token,form);
        assertThat(loyalty.redeem(customer,reward,token,form)).isEqualTo(redemption);
        var saved=loyalty.account(customer).redemptions().getFirst();
        assertThat(saved.deliveryMethod()).isEqualTo("DELIVERY");assertThat(saved.receiverName()).isEqualTo("Người nhận quà");
        assertThat(saved.receiverPhone()).isEqualTo("0912345678");assertThat(saved.deliveryAddress()).isEqualTo("123 Đường mẫu, Hà Nội");
        assertThat(saved.shippingFee()).isZero();assertThat(saved.statusLabel()).isEqualTo("Chờ giao quà");
        form.setDeliveryAddress("456 Đường mới, Hà Nội");
        assertThatThrownBy(()->loyalty.redeem(customer,reward,token,form)).hasMessageContaining("không khớp");
        assertThat(loyalty.balance(customer)).isZero();assertThat(id("SELECT stock FROM loyalty_reward WHERE id=?",reward)).isZero();
    }
    @Test void invalidShippingNeverConsumesPointsOrGiftStock(){
        credit(customer,customer,"1000000");var badPhone=delivery();badPhone.setReceiverPhone("123");
        assertThatThrownBy(()->loyalty.redeem(customer,reward,UUID.randomUUID().toString(),badPhone)).hasMessageContaining("điện thoại");
        var badAddress=delivery();badAddress.setDeliveryAddress("ngắn");
        assertThatThrownBy(()->loyalty.redeem(customer,reward,UUID.randomUUID().toString(),badAddress)).hasMessageContaining("Địa chỉ");
        assertThat(loyalty.balance(customer)).isEqualTo(1000);assertThat(id("SELECT stock FROM loyalty_reward WHERE id=?",reward)).isEqualTo(1);
        assertThat(id("SELECT COUNT(*) FROM loyalty_redemption WHERE customer_id=?",customer)).isZero();
    }
    @Test void deliveryMustShipBeforeReceiptAndCannotBeCancelledInTransit(){
        credit(customer,customer,"1000000");long redemption=loyalty.redeem(customer,reward,UUID.randomUUID().toString(),delivery());
        assertThatThrownBy(()->loyalty.confirmReceived(customer,redemption)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(()->loyalty.process(redemption,"fulfill",admin)).hasMessageContaining("vận chuyển");
        assertThatThrownBy(()->loyalty.ship(redemption,"","",admin)).isInstanceOf(BusinessException.class);
        loyalty.ship(redemption,"Giao hàng mẫu","VD-123",admin);loyalty.ship(redemption,"Giao hàng mẫu","VD-123",admin);
        var saved=loyalty.account(customer).redemptions().getFirst();assertThat(saved.status()).isEqualTo("SHIPPING");
        assertThat(saved.trackingCode()).isEqualTo("VD-123");assertThat(saved.shippedAt()).isNotNull();
        assertThatThrownBy(()->loyalty.cancel(customer,redemption)).hasMessageContaining("vận chuyển");
        assertThatThrownBy(()->loyalty.process(redemption,"cancel",admin)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(()->loyalty.confirmReceived(otherCustomer,redemption)).isInstanceOf(com.dienmay.common.exception.ResourceNotFoundException.class);
        loyalty.confirmReceived(customer,redemption);loyalty.confirmReceived(customer,redemption);
        assertThat(loyalty.account(customer).redemptions().getFirst().status()).isEqualTo("FULFILLED");
        assertThat(loyalty.account(customer).redemptions().getFirst().deliveredAt()).isNotNull();
        assertThat(loyalty.balance(customer)).isZero();
    }
    @Test void pickupStillWorksAndPendingDeliveryCanBeCancelledWithFullRefund(){
        credit(customer,customer,"1000000");long redemption=loyalty.redeem(customer,reward,UUID.randomUUID().toString(),delivery());
        loyalty.cancel(customer,redemption);assertThat(loyalty.balance(customer)).isEqualTo(1000);
        long pickup=loyalty.redeem(customer,reward,UUID.randomUUID().toString());
        assertThatThrownBy(()->loyalty.ship(pickup,"Hãng giao","VD-123",admin)).hasMessageContaining("cửa hàng");
        loyalty.process(pickup,"fulfill",admin);assertThat(loyalty.account(customer).redemptions().getFirst().status()).isEqualTo("FULFILLED");
    }
    @Test void newCatalogContainsThirteenPhotographedKitchenGifts(){
        assertThat(id("SELECT COUNT(*) FROM loyalty_reward WHERE image_url LIKE '/images/rewards/%'")).isEqualTo(13);
        assertThat(id("SELECT points_cost FROM loyalty_reward WHERE code='ELECTRIC_KETTLE'")).isEqualTo(10000);
        assertThat(id("SELECT MAX(reference_value) FROM loyalty_reward WHERE image_url IS NOT NULL")).isLessThanOrEqualTo(250000);
    }
    @Test void deliveryUsesCanonicalTwoLevelAddressAndRejectsWardFromDifferentProvince(){
        credit(customer,customer,"1000000");var form=delivery();form.setStructuredAddress(true);
        form.setProvinceCode("79");form.setWardCode("00004");form.setStreetAddress("12 Nguyễn Tri Phương");
        assertThatThrownBy(()->loyalty.redeem(customer,reward,UUID.randomUUID().toString(),form)).hasMessageContaining("phường/xã");
        assertThat(loyalty.balance(customer)).isEqualTo(1000);assertThat(id("SELECT stock FROM loyalty_reward WHERE id=?",reward)).isEqualTo(1);
        form.setProvinceCode("01");form.setDeliveryAddress("Địa chỉ đầy đủ giả từ client");
        loyalty.redeem(customer,reward,UUID.randomUUID().toString(),form);
        assertThat(loyalty.account(customer).redemptions().getFirst().deliveryAddress()).isEqualTo("12 Nguyễn Tri Phương, Phường Ba Đình, Thành phố Hà Nội");
    }

    @AfterEach void cleanup(){
        reset(histories);
        jdbc.update("DELETE FROM loyalty_redemption WHERE customer_id IN (?,?)",customer,otherCustomer);
        jdbc.update("DELETE FROM loyalty_entry WHERE customer_id IN (?,?)",customer,otherCustomer);
        jdbc.update("DELETE FROM loyalty_reward WHERE id=?",reward);
        jdbc.update("DELETE p FROM payment_refund p JOIN sales_return r ON r.id=p.return_id JOIN invoice i ON i.id=r.invoice_id WHERE i.branch_id=?",branch);
        jdbc.update("DELETE r FROM sales_return_item r JOIN sales_return s ON s.id=r.return_id JOIN invoice i ON i.id=s.invoice_id WHERE i.branch_id=?",branch);
        jdbc.update("DELETE s FROM sales_return s JOIN invoice i ON i.id=s.invoice_id WHERE i.branch_id=?",branch);
        jdbc.update("DELETE p FROM payment p JOIN invoice i ON i.id=p.invoice_id WHERE i.branch_id=?",branch);
        jdbc.update("DELETE l FROM invoice_item l JOIN invoice i ON i.id=l.invoice_id WHERE i.branch_id=?",branch);
        jdbc.update("DELETE FROM invoice WHERE branch_id=?",branch);
        jdbc.update("DELETE p FROM order_payment p JOIN orders o ON o.id=p.order_id WHERE o.branch_id=?",branch);
        jdbc.update("DELETE h FROM order_status_history h JOIN orders o ON o.id=h.order_id WHERE o.branch_id=?",branch);
        jdbc.update("DELETE i FROM order_item i JOIN orders o ON o.id=i.order_id WHERE o.branch_id=?",branch);
        jdbc.update("DELETE FROM orders WHERE branch_id=?",branch);
        for(String token:tokens)jdbc.update("DELETE FROM order_placement_guard WHERE place_token=?",token);tokens.clear();
        jdbc.update("DELETE FROM stock_movement WHERE product_id=?",product);jdbc.update("DELETE FROM stock_quantity WHERE product_id=?",product);
        jdbc.update("DELETE FROM product WHERE id=?",product);jdbc.update("DELETE FROM category WHERE id=?",category);jdbc.update("DELETE FROM brand WHERE id=?",brand);
        jdbc.update("DELETE FROM employee WHERE id=?",employee);jdbc.update("DELETE FROM branch WHERE id=?",branch);
        jdbc.update("DELETE FROM customer WHERE id IN (?,?)",customer,otherCustomer);
    }
}
