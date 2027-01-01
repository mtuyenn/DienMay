package com.dienmay.warranty.mapper;

import com.dienmay.common.exception.BusinessException;
import com.dienmay.warranty.entity.Warranty;
import com.dienmay.sales.entity.InvoiceItem;
import org.springframework.stereotype.Component;

@Component
public class WarrantyMapper {
    public Warranty create(InvoiceItem item) {
        Integer months = item.getWarrantyMonths();
        if (months == null || months <= 0) {
            throw new BusinessException("Chưa đủ snapshot thời hạn bảo hành để cấp hồ sơ.");
        }

        var invoice = item.getInvoice();
        var soldOn = invoice.getCreatedAt().toLocalDate();
        Warranty warranty = new Warranty();
        warranty.setInvoiceItem(item);
        warranty.setSerialItem(item.getSerialItem());
        warranty.setCustomerName(invoice.getCustomerName());
        warranty.setCustomerPhone(invoice.getCustomerPhone());
        warranty.setStartDate(soldOn);
        warranty.setEndDate(soldOn.plusMonths(months));
        warranty.setCreatedAt(invoice.getCreatedAt());
        return warranty;
    }
}
