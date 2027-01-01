package com.dienmay.sales.service;

import com.dienmay.sales.dto.*;
import com.dienmay.sales.entity.*;
import com.dienmay.sales.mapper.InvoiceMapper;
import com.dienmay.sales.repository.*;
import com.dienmay.sales.security.*;
import com.dienmay.organization.repository.BranchRepository;
import com.dienmay.inventory.dto.InventoryChoice;
import com.dienmay.warranty.repository.WarrantyRepository;
import com.dienmay.common.exception.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.*;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly=true)
public class InvoiceQueryService {
    private final SalesAccess access;private final InvoiceRepository invoices;private final InvoiceItemRepository items;
    private final PaymentRepository payments;private final WarrantyRepository warranties;private final InvoiceMapper mapper;
    private final BranchRepository branches;
    public InvoiceQueryService(SalesAccess access,InvoiceRepository invoices,InvoiceItemRepository items,PaymentRepository payments,WarrantyRepository warranties,InvoiceMapper mapper,BranchRepository branches){
        this.access=access;this.invoices=invoices;this.items=items;this.payments=payments;this.warranties=warranties;this.mapper=mapper;this.branches=branches;
    }
    public List<InventoryChoice> branchChoices(SalesActor actor) {
        var employee = access.validate(actor);
        if (!"ADMIN".equals(employee.getRole().getCode())) return List.of();
        return branches.findAll(Sort.by("name")).stream()
                .map(branch -> new InventoryChoice(branch.getId(), branch.getName())).toList();
    }

    public Page<InvoiceView> search(Long branch, LocalDate from, LocalDate to, String code,
                                    String phone, InvoiceStatus status, int page, SalesActor actor) {
        Long scope = access.filterBranch(access.validate(actor), branch);
        if (from != null && to != null && from.isAfter(to)) {
            throw new BusinessException("Ngày bắt đầu không được sau ngày kết thúc.");
        }
        var paging = com.dienmay.common.pagination.PageRequestFactory.of(
                Math.max(0, page), 10, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        return invoices.search(scope, from == null ? null : from.atStartOfDay(),
                        to == null ? null : to.plusDays(1).atStartOfDay(), like(code),
                        like(com.dienmay.common.VietnamesePhone.normalize(phone)), status, paging)
                .map(invoice -> mapper.view(invoice, List.of(), List.of()));
    }

    public InvoiceDetail detail(Long id, SalesActor actor) {
        var employee = access.validate(actor);
        Invoice invoice = invoices.findById(id).orElseThrow(this::missing);
        access.requireBranch(employee, invoice.getBranch().getId());
        var records=warranties.findAllByInvoiceItemInvoiceId(id);
        var ends=records.stream().collect(Collectors.toMap(w->w.getInvoiceItem().getId(),w->w.getEndDate()));
        var voided=records.stream().filter(w->w.getStatus()==com.dienmay.warranty.entity.WarrantyStatus.VOIDED).map(w->w.getInvoiceItem().getId()).collect(Collectors.toSet());
        return new InvoiceDetail(mapper.view(invoice,items.findAllByInvoiceIdOrderByIdAsc(id),payments.findAllByInvoiceIdOrderByIdAsc(id)),ends,voided);
    }
    private ResourceNotFoundException missing(){return new ResourceNotFoundException("Không tìm thấy hóa đơn.");}
    private String like(String value){return com.dienmay.common.pagination.SearchTerms.contains(value,true);}
}
