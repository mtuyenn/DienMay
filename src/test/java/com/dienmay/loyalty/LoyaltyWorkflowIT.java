package com.dienmay.loyalty;

import com.dienmay.common.exception.BusinessException;
import com.dienmay.loyalty.service.LoyaltyService;
import com.dienmay.loyalty.service.OwnedVoucherService;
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
    @Autowired com.dienmay.loyalty.service.RewardCatalogService catalog;
    @Autowired com.dienmay.catalog.service.FileStorageService rewardStorage;
    @Autowired com.dienmay.marketing.service.VoucherService vouchers;
    @Autowired OwnedVoucherService ownedVouchers;
    @Autowired OrderPlacementService placement;
    @Autowired StaffOrderService staff;
    @Autowired OrderLifecycleService lifecycle;
    @Autowired ReturnService returns;
    @Autowired PlatformTransactionManager transactions;
    @MockitoSpyBean OrderStatusHistoryRepository histories;
    String prefix;
    long customer,otherCustomer,branch,employee,shipperEmployee,category,brand,product,reward;
    final List<String> tokens=new ArrayList<>();
    final List<Long> catalogIds=new ArrayList<>();
    final List<String> catalogImages=new ArrayList<>();
    SalesActor admin,shipper;

    @BeforeEach void fixture(){
        prefix="LP"+UUID.randomUUID().toString().replace("-","").substring(0,12);
        customer=customer("a");otherCustomer=customer("b");
        jdbc.update("INSERT INTO branch(code,name) VALUES (?,?)",prefix,prefix);branch=id("SELECT id FROM branch WHERE code=?",prefix);
        jdbc.update("INSERT INTO employee(branch_id,role_id,username,password_hash,full_name) SELECT ?,id,?,'hash',? FROM role WHERE code='ADMIN'",branch,prefix,prefix);
        employee=id("SELECT id FROM employee WHERE username=?",prefix);admin=new SalesActor(employee,branch,Set.of("ROLE_ADMIN"));
        jdbc.update("INSERT INTO employee(branch_id,role_id,username,password_hash,full_name) SELECT ?,id,?,'hash',? FROM role WHERE code='SHIPPER'",branch,prefix+"ship",prefix+" giao hàng");
        shipperEmployee=id("SELECT id FROM employee WHERE username=?",prefix+"ship");shipper=new SalesActor(shipperEmployee,branch,Set.of("ROLE_SHIPPER"));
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
    Long change(long orderId,OrderStatus status,BigDecimal cash){
        long version=id("SELECT version FROM orders WHERE id=?",orderId);
        if(status==OrderStatus.SHIPPING){staff.claimDelivery(orderId,version,shipper);return null;}
        if(status==OrderStatus.COMPLETED)return staff.completeDelivery(orderId,version,cash,shipper);
        return staff.change(orderId,version,status,"Kiểm thử",cash,admin);
    }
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
        assertThat(change(order.id(),OrderStatus.COMPLETED,order.totalAmount())).isEqualTo(invoice);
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
    com.dienmay.loyalty.dto.RewardForm giftForm(){
        var form=new com.dienmay.loyalty.dto.RewardForm();form.setName(prefix+" quà bếp");form.setDescription("Quà nhà bếp nhỏ");form.setPointsCost(1000L);form.setReferenceValue(new BigDecimal("25000"));form.setInitialStock(3);return form;
    }
    org.springframework.mock.web.MockMultipartFile giftPhoto()throws Exception{return new org.springframework.mock.web.MockMultipartFile("photo","gift.jpg","image/jpeg",java.nio.file.Files.readAllBytes(java.nio.file.Path.of("src/main/resources/static/images/rewards/wooden-spoons.jpg")));}
    long createGift(com.dienmay.loyalty.dto.RewardForm form)throws Exception{
        long id=catalog.create(form,giftPhoto(),admin);catalogIds.add(id);catalogImages.add(catalog.edit(id,admin).imageUrl());return id;
    }
    @Test void catalogCreateEditAndVisibilityKeepStockAndOldRedemptionSnapshots()throws Exception{
        var form=giftForm();long gift=createGift(form);
        assertThat(loyalty.account(customer).rewards()).anyMatch(r->r.id()==gift&&r.stock()==3&&r.imageUrl().startsWith("/uploads/"));
        credit(customer,customer,"1000000");long redemption=loyalty.redeem(customer,gift,UUID.randomUUID().toString());
        var edit=catalog.edit(gift,admin);String oldPhoto=edit.imageUrl();
        edit.form().setName("Tên quà đã sửa");edit.form().setPointsCost(1500L);edit.form().setInitialStock(99999);edit.form().setActive(false);
        catalog.update(gift,edit.form(),null,admin);
        assertThat(catalog.edit(gift,admin).stock()).isEqualTo(2);assertThat(catalog.edit(gift,admin).imageUrl()).isEqualTo(oldPhoto);
        assertThat(loyalty.account(customer).rewards()).noneMatch(r->r.id()==gift);
        assertThatThrownBy(()->loyalty.checkout(customer,gift)).isInstanceOf(com.dienmay.common.exception.ResourceNotFoundException.class);
        var previous=loyalty.account(customer).redemptions().getFirst();assertThat(previous.rewardName()).isEqualTo(form.getName());assertThat(previous.pointsCost()).isEqualTo(1000);
        loyalty.cancel(customer,redemption);assertThat(loyalty.balance(customer)).isEqualTo(1000);assertThat(catalog.edit(gift,admin).stock()).isEqualTo(3);
        catalog.visibility(gift,true,admin);assertThat(loyalty.checkout(customer,gift).reward().name()).isEqualTo("Tên quà đã sửa");
        catalog.update(gift,edit.form(),giftPhoto(),admin);String replaced=catalog.edit(gift,admin).imageUrl();catalogImages.add(replaced);assertThat(replaced).isNotEqualTo(oldPhoto);
    }
    @Test void catalogRejectsDuplicatesInvalidValuesPhotosAndNonAdmin()throws Exception{
        var form=giftForm();long gift=createGift(form);
        assertThatThrownBy(()->catalog.create(form,giftPhoto(),admin)).hasMessageContaining("đã được lưu");
        assertThat(id("SELECT COUNT(*) FROM loyalty_reward WHERE code=?","GIFT_"+form.getSubmissionToken().replace("-",""))).isEqualTo(1);
        assertThatThrownBy(()->catalog.create(giftForm(),giftPhoto(),shipper)).isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        assertThatThrownBy(()->catalog.visibility(gift,false,shipper)).isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        var invalid=giftForm();invalid.setReferenceValue(new BigDecimal("250001"));assertThatThrownBy(()->catalog.create(invalid,giftPhoto(),admin)).hasMessageContaining("250.000");
        invalid.setReferenceValue(new BigDecimal("25000"));invalid.setPointsCost(0L);assertThatThrownBy(()->catalog.update(gift,invalid,null,admin)).hasMessageContaining("tối thiểu");
        assertThatThrownBy(()->catalog.create(giftForm(),null,admin)).hasMessageContaining("chọn ảnh");
        var fake=new org.springframework.mock.web.MockMultipartFile("photo","fake.jpg","image/jpeg",new byte[]{1,2,3});
        assertThatThrownBy(()->catalog.create(giftForm(),fake,admin)).hasMessageContaining("định dạng");
        assertThat(catalog.edit(gift,admin).form().getPointsCost()).isEqualTo(1000);
    }
    @Test void rolledBackCatalogCreateRemovesUploadedFileAndDatabaseRow()throws Exception{
        var form=giftForm();var photo=giftPhoto();String[] uploaded={null};
        assertThatThrownBy(()->new TransactionTemplate(transactions).executeWithoutResult(tx->{long id=catalog.create(form,photo,admin);uploaded[0]=catalog.edit(id,admin).imageUrl();throw new BusinessException("Rollback thử ảnh");})).hasMessageContaining("Rollback");
        assertThat(id("SELECT COUNT(*) FROM loyalty_reward WHERE code=?","GIFT_"+form.getSubmissionToken().replace("-",""))).isZero();
        assertThat(uploaded[0]).isNotNull();assertThat(java.nio.file.Files.exists(rewardStorage.getRoot().resolve(uploaded[0].substring("/uploads/".length())))).isFalse();
    }
    @Test void changedPointsCostRequiresConfirmationBeforeSpendingFromOldCheckout()throws Exception{
        long gift=createGift(giftForm());credit(customer,customer,"2000000");
        var delivery=new com.dienmay.loyalty.dto.RewardDeliveryForm();delivery.setExpectedPointsCost(1000L);
        var edit=catalog.edit(gift,admin).form();edit.setPointsCost(1500L);catalog.update(gift,edit,null,admin);
        String token=UUID.randomUUID().toString();
        assertThatThrownBy(()->loyalty.redeem(customer,gift,token,delivery)).hasMessageContaining("đã thay đổi");
        assertThat(loyalty.balance(customer)).isEqualTo(2000);assertThat(catalog.edit(gift,admin).stock()).isEqualTo(3);
        delivery.setExpectedPointsCost(1500L);loyalty.redeem(customer,gift,token,delivery);
        assertThat(loyalty.balance(customer)).isEqualTo(500);assertThat(catalog.edit(gift,admin).stock()).isEqualTo(2);
    }
    long voucherGift(int percent,String minimum,String maximum){
        var form=giftForm();form.setRewardType("VOUCHER");form.setVoucherPercent(percent);form.setVoucherMinOrder(new BigDecimal(minimum));form.setVoucherValidDays(30);
        form.setReferenceValue(new BigDecimal(maximum));form.setPointsCost(new BigDecimal(maximum).divide(new BigDecimal("25")).longValueExact());form.setInitialStock(10);
        long id=catalog.create(form,null,admin);catalogIds.add(id);return id;
    }
    String issueVoucher(int percent,String minimum,String maximum){long gift=voucherGift(percent,minimum,maximum);loyalty.redeem(customer,gift,UUID.randomUUID().toString());return ownedVouchers.wallet(customer,null).getFirst().code();}
    PlaceOrderRequest couponOrder(String code,int quantity){
        String token=UUID.randomUUID().toString();tokens.add(token);
        return new PlaceOrderRequest(token,branch,DeliveryType.DELIVERY,OrderPaymentMethod.COD,"Người nhận","0901234567","12 Đường mẫu, Hà Nội",null,List.of(new OrderLineRequest(product,quantity)),code);
    }
    @Test void pointsVoucherIsIssuedOnceWithoutShippingAndOnlyOwnerCanUseIt(){
        credit(customer,customer,"100000000");long gift=voucherGift(10,"1000000","100000");String token=UUID.randomUUID().toString();
        var form=new com.dienmay.loyalty.dto.RewardDeliveryForm();form.setDeliveryMethod("DELIVERY");form.setExpectedPointsCost(4000L);
        long redemption=loyalty.redeem(customer,gift,token,form);assertThat(form.getDeliveryMethod()).isEqualTo("VOUCHER");
        assertThat(loyalty.redeem(customer,gift,token,form)).isEqualTo(redemption);assertThat(loyalty.balance(customer)).isEqualTo(96000);
        var wallet=ownedVouchers.wallet(customer,null);assertThat(wallet).hasSize(1);var coupon=wallet.getFirst();assertThat(coupon.percent()).isEqualTo(10);
        assertThat(coupon.expiresAt()).isAfter(java.time.LocalDateTime.now().plusDays(29));
        assertThat(vouchers.preview(coupon.code(),new BigDecimal("999999"),customer).valid()).isFalse();
        assertThat(vouchers.preview(coupon.code().toLowerCase(),new BigDecimal("1000000"),customer).discountAmount()).isEqualByComparingTo("100000");
        assertThat(vouchers.preview(coupon.code(),new BigDecimal("9000000"),customer).discountAmount()).isEqualByComparingTo("100000");
        assertThat(vouchers.preview(coupon.code(),new BigDecimal("1000000"),otherCustomer).valid()).isFalse();
        assertThat(vouchers.preview(coupon.code(),new BigDecimal("1000000")).valid()).isFalse();
        assertThat(ownedVouchers.wallet(otherCustomer,null)).isEmpty();
        assertThatThrownBy(()->loyalty.cancel(customer,redemption)).isInstanceOf(BusinessException.class);
    }
    @Test void orderUsesExactlyOneOwnedVoucherAndCancellationRestoresIt(){
        credit(customer,customer,"100000000");String code=issueVoucher(20,"3000000","300000");
        jdbc.update("UPDATE product SET price=2000000 WHERE id=?",product);
        var request=couponOrder(code,2);var order=placement.place(request,new CustomerActor(customer));
        assertThat(order.subtotal()).isEqualByComparingTo("4000000");assertThat(order.discountAmount()).isEqualByComparingTo("300000");assertThat(order.totalAmount()).isEqualByComparingTo("3700000");
        assertThat(placement.place(request,new CustomerActor(customer)).id()).isEqualTo(order.id());
        assertThat(id("SELECT used_order_id FROM loyalty_voucher WHERE code=?",code)).isEqualTo(order.id());
        assertThatThrownBy(()->placement.place(couponOrder(code,2),new CustomerActor(customer))).hasMessageContaining("đã dùng");
        lifecycle.cancel(order.code(),"Đổi lựa chọn",new CustomerActor(customer));assertThat(ownedVouchers.wallet(customer,null).getFirst().status()).isEqualTo("AVAILABLE");
        var again=placement.place(couponOrder(code,2),new CustomerActor(customer));long invoice=complete(again);
        assertThat(id("SELECT total_amount FROM invoice WHERE id=?",invoice)).isEqualTo(3700000);
        assertThat(ownedVouchers.wallet(customer,null).getFirst().status()).isEqualTo("USED");
    }
    @Test void thirtyPercentVoucherCapsAtOneMillionAndExpiredOrCombinedCodesAreRejected(){
        credit(customer,customer,"100000000");String code=issueVoucher(30,"5000000","1000000");
        assertThat(vouchers.preview(code,new BigDecimal("4999999"),customer).valid()).isFalse();
        assertThat(vouchers.preview(code,new BigDecimal("5000000"),customer).discountAmount()).isEqualByComparingTo("1000000");
        assertThat(vouchers.preview(code,new BigDecimal("10000000"),customer).discountAmount()).isEqualByComparingTo("1000000");
        assertThatThrownBy(()->placement.place(couponOrder(code+",SALE10",1),new CustomerActor(customer))).hasMessageContaining("1 mã");
        assertThat(id("SELECT COUNT(*) FROM orders WHERE customer_id=?",customer)).isZero();
        jdbc.update("UPDATE loyalty_voucher SET created_at=?,expires_at=? WHERE code=?",java.time.LocalDateTime.now().minusDays(31),java.time.LocalDateTime.now().minusDays(1),code);
        assertThat(vouchers.preview(code,new BigDecimal("10000000"),customer).valid()).isFalse();assertThat(ownedVouchers.wallet(customer,null).getFirst().status()).isEqualTo("EXPIRED");
    }
    @Test void publicCampaignCodeStillWorksButCannotBeCombinedWithOwnedCode(){
        credit(customer,customer,"100000000");String owned=issueVoucher(10,"1000000","100000");
        var form=new com.dienmay.marketing.dto.VoucherForm();form.setCode(prefix+"SALE");form.setName("Mã chương trình");form.setDiscountValue(new BigDecimal("50000"));form.setUsageLimit(10);
        form.setStartsAt(java.time.LocalDateTime.now().minusHours(1).toString());form.setEndsAt(java.time.LocalDateTime.now().plusDays(1).toString());
        long publicId=vouchers.submit(form,employee);vouchers.approve(publicId,employee);
        assertThatThrownBy(()->placement.place(couponOrder(form.getCode()+" "+owned,1),new CustomerActor(customer))).hasMessageContaining("1 mã");
        var order=placement.place(couponOrder(form.getCode(),1),new CustomerActor(customer));assertThat(order.discountAmount()).isEqualByComparingTo("50000");
        assertThat(ownedVouchers.wallet(customer,null).getFirst().status()).isEqualTo("AVAILABLE");
    }
    @Test void failedOrderRollsBackVoucherReservationAndTwoOrdersCannotUseSameCode()throws Exception{
        credit(customer,customer,"100000000");String code=issueVoucher(10,"1000000","100000");jdbc.update("UPDATE product SET price=1500000 WHERE id=?",product);
        doThrow(new BusinessException("Lỗi sau giữ voucher")).when(histories).save(any());
        assertThatThrownBy(()->placement.place(couponOrder(code,1),new CustomerActor(customer))).hasMessageContaining("sau giữ voucher");reset(histories);
        assertThat(ownedVouchers.wallet(customer,null).getFirst().status()).isEqualTo("AVAILABLE");
        var requests=List.of(couponOrder(code,1),couponOrder(code,1));var pool=Executors.newFixedThreadPool(2);var barrier=new CyclicBarrier(2);
        try{var futures=new ArrayList<Future<Boolean>>();for(var request:requests)futures.add(pool.submit(()->{barrier.await(10,TimeUnit.SECONDS);try{placement.place(request,new CustomerActor(customer));return true;}catch(BusinessException error){return false;}}));
            int successes=0;for(var future:futures)if(future.get(20,TimeUnit.SECONDS))successes++;assertThat(successes).isEqualTo(1);
            assertThat(id("SELECT COUNT(*) FROM orders WHERE customer_id=?",customer)).isEqualTo(1);
        }finally{pool.shutdownNow();}
    }

    @AfterEach void cleanup(){
        reset(histories);
        jdbc.update("DELETE FROM loyalty_voucher WHERE customer_id IN (?,?)",customer,otherCustomer);
        jdbc.update("DELETE FROM loyalty_redemption WHERE customer_id IN (?,?)",customer,otherCustomer);
        jdbc.update("DELETE FROM loyalty_entry WHERE customer_id IN (?,?)",customer,otherCustomer);
        for(long id:catalogIds)jdbc.update("DELETE FROM loyalty_reward WHERE id=?",id);catalogIds.clear();
        for(String image:catalogImages)rewardStorage.delete(image);catalogImages.clear();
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
        jdbc.update("DELETE FROM voucher WHERE created_by_id=?",employee);
        jdbc.update("DELETE FROM product WHERE id=?",product);jdbc.update("DELETE FROM category WHERE id=?",category);jdbc.update("DELETE FROM brand WHERE id=?",brand);
        jdbc.update("DELETE FROM employee WHERE id IN (?,?)",employee,shipperEmployee);jdbc.update("DELETE FROM branch WHERE id=?",branch);
        jdbc.update("DELETE FROM customer WHERE id IN (?,?)",customer,otherCustomer);
    }
}
