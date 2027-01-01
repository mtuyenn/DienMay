package com.dienmay.sales.dto;

import java.math.BigDecimal;

public class InstallmentCreateForm {
    private Long planId;
    private Long invoiceId;
    private String customerName;
    private String customerPhone;
    private String idCardLast4;
    private BigDecimal principalAmount;
    private BigDecimal downPaymentAmount;
    private String note;

    public Long getPlanId() { return planId; }
    public void setPlanId(Long value) { this.planId = value; }
    public Long getInvoiceId() { return invoiceId; }
    public void setInvoiceId(Long value) { this.invoiceId = value; }
    public String getCustomerName() { return customerName; }
    public void setCustomerName(String value) { this.customerName = value; }
    public String getCustomerPhone() { return customerPhone; }
    public void setCustomerPhone(String value) { this.customerPhone = value; }
    public String getIdCardLast4() { return idCardLast4; }
    public void setIdCardLast4(String value) { this.idCardLast4 = value; }
    public BigDecimal getPrincipalAmount() { return principalAmount; }
    public void setPrincipalAmount(BigDecimal value) { this.principalAmount = value; }
    public BigDecimal getDownPaymentAmount() { return downPaymentAmount; }
    public void setDownPaymentAmount(BigDecimal value) { this.downPaymentAmount = value; }
    public String getNote() { return note; }
    public void setNote(String value) { this.note = value; }
}
