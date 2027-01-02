package com.dienmay.orders.service;

import com.dienmay.orders.entity.*;
import com.dienmay.orders.repository.*;
import com.dienmay.orders.security.CustomerActor;
import com.dienmay.organization.entity.Employee;
import com.dienmay.organization.repository.EmployeeRepository;
import com.dienmay.sales.security.SalesAccess;
import com.dienmay.sales.security.SalesActor;
import com.dienmay.sales.service.InvoiceWriter;
import com.dienmay.sales.repository.InvoiceRepository;
import com.dienmay.sales.entity.PaymentMethod;
import com.dienmay.inventory.context.ActorType;
import com.dienmay.inventory.serial.SerialStatus;
import com.dienmay.common.exception.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Service
public class StaffOrderService {
    private final OrderRepository orders;
    private final OrderItemRepository items;
    private final OrderPaymentRepository payments;
    private final OrderStatusHistoryRepository history;
    private final InvoiceRepository invoices;
    private final InvoiceWriter writer;
    private final OrderLifecycleService lifecycle;
    private final SalesAccess access;
    private final StaffOrderRules rules;
    private final Clock clock;
    private final ObjectProvider<EmployeeRepository> employees;
    private com.dienmay.loyalty.service.LoyaltyService loyalty;

    public StaffOrderService(OrderRepository orders, OrderItemRepository items, OrderPaymentRepository payments,
                             OrderStatusHistoryRepository history, InvoiceRepository invoices, InvoiceWriter writer,
                             OrderLifecycleService lifecycle, SalesAccess access, StaffOrderRules rules, Clock clock) {
        this(orders, items, payments, history, invoices, writer, lifecycle, access, rules, clock, null);
    }

    public StaffOrderService(OrderRepository orders, OrderItemRepository items, OrderPaymentRepository payments,
                             OrderStatusHistoryRepository history, InvoiceRepository invoices, InvoiceWriter writer,
                             OrderLifecycleService lifecycle, SalesAccess access, StaffOrderRules rules, Clock clock,
                             ObjectProvider<EmployeeRepository> employees) {
        this.orders = orders;
        this.items = items;
        this.payments = payments;
        this.history = history;
        this.invoices = invoices;
        this.writer = writer;
        this.lifecycle = lifecycle;
        this.access = access;
        this.rules = rules;
        this.clock = clock;
        this.employees = employees;
    }

    @Autowired
    public StaffOrderService(OrderRepository orders, OrderItemRepository items, OrderPaymentRepository payments,
                             OrderStatusHistoryRepository history, InvoiceRepository invoices, InvoiceWriter writer,
                             OrderLifecycleService lifecycle, SalesAccess access, StaffOrderRules rules, Clock clock,
                             ObjectProvider<EmployeeRepository> employees,com.dienmay.loyalty.service.LoyaltyService loyalty) {
        this(orders,items,payments,history,invoices,writer,lifecycle,access,rules,clock,employees);
        this.loyalty=loyalty;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Long change(Long id, Long expectedVersion, OrderStatus target, String reason, BigDecimal cashReceived, SalesActor actor) {
        return change(id, expectedVersion, target, reason, cashReceived, null, null, null, null, actor);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Long change(Long id, Long expectedVersion, OrderStatus target, String reason, BigDecimal cashReceived,
                       PaymentMethod collectedMethod, String paymentReference, SalesActor actor) {
        return change(id, expectedVersion, target, reason, cashReceived, collectedMethod, paymentReference, null, null, actor);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Long change(Long id, Long expectedVersion, OrderStatus target, String reason, BigDecimal cashReceived,
                       PaymentMethod collectedMethod, String paymentReference,
                       String shippingCarrier, String trackingCode, SalesActor actor) {
        var employee = access.validate(actor);
        var order = orders.findForUpdate(id).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng."));
        access.requireBranch(employee, order.getBranch().getId());
        if(order.getDeliveryType()==DeliveryType.DELIVERY && (target==OrderStatus.SHIPPING||target==OrderStatus.COMPLETED))
            throw new BusinessException("Nhân viên giao hàng nhận giao và xác nhận hoàn tất trên trang giao hàng.");
        LocalDateTime now = LocalDateTime.now(clock);
        if (target == OrderStatus.CONFIRMED && (order.getStatus() == OrderStatus.EXPIRED
                || (order.getStatus() == OrderStatus.PLACED && order.getExpiresAt() != null && !now.isBefore(order.getExpiresAt())))) {
            throw new BusinessException("Đơn đã hết hạn.");
        }
        if (expectedVersion == null || !expectedVersion.equals(order.getVersion())) {
            throw new BusinessException("Đơn đã được cập nhật, tải lại.");
        }
        rules.check(order.getStatus(), target, order.getDeliveryType());
        if (target == OrderStatus.CANCELLED) {
            String paymentStatus = payments.findByOrderId(order.getId()).map(OrderPayment::getStatus).orElse(null);
            if (!rules.canCancel(order.getStatus(), paymentStatus, actor.hasRole("STAFF"))) {
                throw new org.springframework.security.access.AccessDeniedException("Không có quyền hủy đơn ở trạng thái này.");
            }
            lifecycle.releaseByEmployee(order, employee.getId(), rules.reason(reason), now);
            orders.flush();
            return null;
        }
        var allocations = lifecycle.lockReservations(order);
        for (var link : allocations) {
            if (link.getSerialItem().getStatus() != SerialStatus.RESERVED
                    || !link.getSerialItem().getBranch().getId().equals(order.getBranch().getId())) {
                throw new BusinessException("Hàng giữ của đơn không còn hợp lệ.");
            }
        }
        Long invoiceId = null;
        String eventNote;
        String cleanNote = trimMax(reason, 180);
        if (target == OrderStatus.CONFIRMED) {
            order.setExpiresAt(null);
            allocations.forEach(l -> l.getSerialItem().setReservedUntil(null));
            eventNote = cleanNote != null
                    ? "Đã xác nhận đơn hàng — " + cleanNote
                    : "Đã xác nhận đơn hàng, sẵn sàng xuất kho giao vận";
        } else if (target == OrderStatus.SHIPPING) {
            String carrier = trimMax(shippingCarrier, 60);
            String tracking = trimMax(trackingCode, 60);
            if (carrier != null) order.setShippingCarrier(carrier);
            if (tracking != null) order.setTrackingCode(tracking);
            order.setShippedAt(now);
            StringBuilder sb = new StringBuilder("Đã xuất kho & bàn giao vận chuyển");
            if (carrier != null) sb.append(": ").append(carrier);
            if (tracking != null) sb.append(" · Mã vận đơn: ").append(tracking);
            if (cleanNote != null) sb.append(" — ").append(cleanNote);
            eventNote = trimMax(sb.toString(), 255);
        } else if (target == OrderStatus.COMPLETED) {
            invoiceId = issueInvoiceAndRelease(order, employee, allocations, cashReceived, collectedMethod, paymentReference, now);
            if (order.getPaymentMethod() == OrderPaymentMethod.ONLINE) {
                eventNote = "Xác nhận đã giao hàng thành công — Xuất hóa đơn & kích hoạt bảo hành";
            } else {
                PaymentMethod m = collectedMethod == null ? PaymentMethod.CASH : collectedMethod;
                String methodLabel = switch (m) {
                    case CASH -> "Tiền mặt COD";
                    case TRANSFER -> "Chuyển khoản COD";
                    case CARD -> "Quẹt thẻ COD";
                    default -> "COD";
                };
                eventNote = "Đã giao hàng & thu tiền (" + methodLabel + ") — Xuất hóa đơn & kích hoạt bảo hành";
            }
        } else {
            eventNote = cleanNote != null ? cleanNote : "Đã cập nhật trạng thái đơn hàng";
        }
        recordHistoryAndSave(order, target, ActorType.EMPLOYEE, employee.getId(), eventNote, now);
        return invoiceId;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void claimDelivery(Long id,Long expectedVersion,SalesActor actor){
        var employee=deliveryEmployee(actor);
        var order=orders.findForUpdate(id).orElseThrow(()->new ResourceNotFoundException("Không tìm thấy đơn giao hàng."));
        if(order.getDeliveryType()!=DeliveryType.DELIVERY)throw new BusinessException("Đơn này không giao tận nơi.");
        if(order.getDeliveryEmployeeId()!=null){
            if(order.getDeliveryEmployeeId().equals(employee.getId())&&order.getStatus()==OrderStatus.SHIPPING)return;
            throw new BusinessException("Đơn đã được nhận giao hoặc đã kết thúc. Vui lòng tải lại danh sách.");
        }
        if(order.getStatus()!=OrderStatus.CONFIRMED&&order.getStatus()!=OrderStatus.SHIPPING)
            throw new BusinessException("Chỉ nhận giao đơn đã được admin xác nhận.");
        if(expectedVersion==null||!expectedVersion.equals(order.getVersion()))throw new BusinessException("Đơn đã được cập nhật, tải lại.");
        var allocations=lifecycle.lockReservations(order);
        checkDeliveryReservations(order,allocations);
        order.setDeliveryEmployeeId(employee.getId());
        if(order.getShippingCarrier()==null||order.getShippingCarrier().isBlank())order.setShippingCarrier("Giao hàng Thế Giới Điện Máy");
        if(order.getTrackingCode()==null||order.getTrackingCode().isBlank())order.setTrackingCode("GH-"+order.getCode());
        var now=LocalDateTime.now(clock);if(order.getShippedAt()==null)order.setShippedAt(now);
        recordHistoryAndSave(order,OrderStatus.SHIPPING,ActorType.EMPLOYEE,employee.getId(),"Nhân viên giao hàng "+employee.getFullName()+" đã nhận giao đơn.",now);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Long completeDelivery(Long id,Long expectedVersion,BigDecimal cashReceived,SalesActor actor){
        var employee=deliveryEmployee(actor);
        var order=orders.findForUpdate(id).orElseThrow(()->new ResourceNotFoundException("Không tìm thấy đơn giao hàng."));
        if(order.getDeliveryType()!=DeliveryType.DELIVERY||!employee.getId().equals(order.getDeliveryEmployeeId()))
            throw new org.springframework.security.access.AccessDeniedException("Bạn chỉ được hoàn thành đơn do mình nhận giao.");
        // Gửi lại sau khi giao thành công không được xuất thêm hóa đơn/thu COD/cộng điểm.
        if(order.getStatus()==OrderStatus.COMPLETED)return invoices.findByOrderId(id).orElseThrow(()->new BusinessException("Không tìm thấy hóa đơn của đơn đã hoàn tất.")).getId();
        if(order.getStatus()!=OrderStatus.SHIPPING)throw new BusinessException("Chỉ hoàn thành đơn đang giao.");
        if(expectedVersion==null||!expectedVersion.equals(order.getVersion()))throw new BusinessException("Đơn đã được cập nhật, tải lại.");
        var allocations=lifecycle.lockReservations(order);checkDeliveryReservations(order,allocations);
        var now=LocalDateTime.now(clock);
        Long invoice=issueInvoiceAndRelease(order,employee,allocations,cashReceived,PaymentMethod.CASH,null,now);
        recordHistoryAndSave(order,OrderStatus.COMPLETED,ActorType.EMPLOYEE,employee.getId(),
                "Nhân viên giao hàng "+employee.getFullName()+" xác nhận giao thành công"+(order.getPaymentMethod()==OrderPaymentMethod.COD?" và đã thu COD.":"; đơn đã thanh toán online."),now);
        return invoice;
    }

    private Employee deliveryEmployee(SalesActor actor){
        return com.dienmay.orders.security.DeliveryAccess.validate(employees==null?null:employees.getObject(),actor);
    }
    private void checkDeliveryReservations(CustomerOrder order,List<OrderItemSerial> allocations){
        for(var link:allocations)if(link.getSerialItem().getStatus()!=SerialStatus.RESERVED
                ||!link.getSerialItem().getBranch().getId().equals(order.getBranch().getId()))
            throw new BusinessException("Hàng giữ của đơn không còn hợp lệ.");
    }

    /** Khách hàng tự xác nhận đã nhận hàng cho đơn đã thanh toán ONLINE đang giao. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Long confirmReceivedByCustomer(String code, CustomerActor actor) {
        CustomerOrder order = lifecycle.lockOwnedOrder(code, actor);
        if (order.getStatus() != OrderStatus.SHIPPING) {
            throw new BusinessException("Chỉ có thể xác nhận nhận hàng khi đơn đang ở trạng thái Đang giao.");
        }
        if (order.getPaymentMethod() != OrderPaymentMethod.ONLINE) {
            throw new BusinessException("Đơn COD cần xác nhận thu tiền khi giao hàng từ quản trị viên.");
        }
        EmployeeRepository empRepo = employees == null ? null : employees.getIfAvailable();
        Employee issuer = empRepo == null ? null
                : empRepo.findActiveAdmins(PageRequest.of(0, 1)).stream().findFirst().orElse(null);
        if (issuer == null) {
            throw new BusinessException("Không tìm thấy tài khoản quản trị hoạt động để xuất hóa đơn.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        var allocations = lifecycle.lockReservations(order);
        for (var link : allocations) {
            if (link.getSerialItem().getStatus() != SerialStatus.RESERVED
                    || !link.getSerialItem().getBranch().getId().equals(order.getBranch().getId())) {
                throw new BusinessException("Hàng giữ của đơn không còn hợp lệ.");
            }
        }
        Long invoiceId = issueInvoiceAndRelease(order, issuer, allocations, null, null, null, now);
        recordHistoryAndSave(order, OrderStatus.COMPLETED, ActorType.CUSTOMER, actor.customerId(),
                "Khách hàng xác nhận đã nhận được hàng — Xuất hóa đơn & kích hoạt bảo hành", now);
        return invoiceId;
    }

    private Long issueInvoiceAndRelease(CustomerOrder order, Employee issuer, List<OrderItemSerial> allocations,
                                        BigDecimal cashReceived, PaymentMethod collectedMethod,
                                        String paymentReference, LocalDateTime now) {
        if (invoices.existsByOrderId(order.getId())) {
            throw new BusinessException("Đơn đã có hóa đơn, không thể hoàn tất lần hai.");
        }
        List<InvoiceWriter.Line> prepared = new ArrayList<>();
        for (var item : items.findAllByOrderIdOrderByIdAsc(order.getId())) {
            if (item.getProduct().isTracksSerial()) {
                var selected = allocations.stream().filter(l -> l.getOrderItem().getId().equals(item.getId())).toList();
                if (selected.size() != item.getQuantity()) {
                    throw new BusinessException("Thiếu Serial đã giữ cho " + item.getProduct().getName());
                }
                for (var allocation : selected) {
                    prepared.add(new InvoiceWriter.Line(item.getProduct(), allocation.getSerialItem(), 1, item.getUnitPrice(), item.getUnitPrice()));
                }
            } else {
                prepared.add(new InvoiceWriter.Line(item.getProduct(), null, item.getQuantity(), item.getUnitPrice(), item.getLineTotal()));
            }
        }
        InvoiceWriter.Tender tender;
        if (order.getPaymentMethod() == OrderPaymentMethod.ONLINE) {
            var paid = payments.findByOrderId(order.getId()).filter(p -> "PAID".equals(p.getStatus()))
                    .orElseThrow(() -> new BusinessException("Đơn ONLINE chưa có khoản thu hợp lệ."));
            if (paid.getAmount().compareTo(order.getTotalAmount()) != 0 || !"ONLINE".equals(paid.getMethod())) {
                throw new BusinessException("Khoản thu không khớp tổng đơn.");
            }
            if (cashReceived != null) {
                throw new BusinessException("Đơn đã thanh toán ONLINE không nhận thêm tiền mặt.");
            }
            tender = new InvoiceWriter.Tender(PaymentMethod.ONLINE, paid.getAmount(), null, "ORDER-" + order.getCode(), paid.getPaidAt());
        } else {
            PaymentMethod actualMethod = collectedMethod == null ? PaymentMethod.CASH : collectedMethod;
            if (actualMethod == PaymentMethod.ONLINE) {
                throw new BusinessException("Đơn COD chỉ chấp nhận Tiền mặt, Thẻ hoặc Chuyển khoản.");
            }
            String ref = trimMax(paymentReference, 100);
            tender = actualMethod == PaymentMethod.CASH
                    ? new InvoiceWriter.Tender(PaymentMethod.CASH, order.getTotalAmount(), cashReceived, null, now)
                    : new InvoiceWriter.Tender(actualMethod, order.getTotalAmount(), null, ref, now);
        }
        BigDecimal discount = order.getDiscountAmount() == null ? BigDecimal.ZERO : order.getDiscountAmount();
        var invoice = writer.issue(new InvoiceWriter.Draft(
                order.getBranch(), issuer, order.getId(), UUID.randomUUID().toString(), order.getRequestHash(),
                order.getReceiverName(), order.getReceiverPhone(), order.getNote(),
                order.getSubtotal(), discount, order.getTotalAmount(), now, prepared, List.of(tender), true));
        if(loyalty!=null)loyalty.earn(order.getCustomer().getId(),invoice.id(),order.getTotalAmount(),order.getCode());
        allocations.forEach(link -> link.setReleasedAt(now));
        order.setExpiresAt(null);
        return invoice.id();
    }

    private void recordHistoryAndSave(CustomerOrder order, OrderStatus target, ActorType actorType,
                                      Long actorId, String note, LocalDateTime now) {
        OrderStatusHistory event = new OrderStatusHistory();
        event.setOrder(order);
        event.setFromStatus(order.getStatus());
        event.setToStatus(target);
        event.setActorType(actorType);
        event.setActorId(actorId);
        event.setNote(note);
        event.setChangedAt(now);
        history.save(event);
        order.setStatus(target);
        order.setUpdatedAt(now);
        orders.flush();
    }

    private static String trimMax(String raw, int max) {
        if (raw == null) return null;
        String t = raw.strip();
        if (t.isEmpty()) return null;
        return t.length() <= max ? t : t.substring(0, max);
    }
}
