package com.dienmay.sales.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "installment_contract")
public class InstallmentContract {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "contract_code", nullable = false, length = 40, unique = true)
    private String contractCode;

    @Column(name = "invoice_id", unique = true)
    private Long invoiceId;

    @Column(name = "order_id", unique = true)
    private Long orderId;

    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @Column(name = "plan_id", nullable = false)
    private Long planId;

    @Column(name = "customer_name", nullable = false, length = 120)
    private String customerName;

    @Column(name = "customer_phone", nullable = false, length = 20)
    private String customerPhone;

    @Column(name = "id_card_last4", length = 8)
    private String idCardLast4;

    @Column(name = "principal_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal principalAmount;

    @Column(name = "down_payment_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal downPaymentAmount;

    @Column(name = "financed_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal financedAmount;

    @Column(name = "total_interest", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalInterest = BigDecimal.ZERO;

    @Column(name = "total_payable", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalPayable;

    @Column(name = "paid_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal paidAmount = BigDecimal.ZERO;

    @Column(name = "term_months", nullable = false)
    private int termMonths;

    @Column(name = "monthly_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal monthlyAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    private InstallmentContractStatus status;

    @Column(name = "note", length = 255)
    private String note;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @Column(name = "approved_by")
    private Long approvedBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public String getContractCode() { return contractCode; }
    public void setContractCode(String value) { this.contractCode = value; }
    public Long getInvoiceId() { return invoiceId; }
    public void setInvoiceId(Long value) { this.invoiceId = value; }
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long value) { this.orderId = value; }
    public Long getBranchId() { return branchId; }
    public void setBranchId(Long value) { this.branchId = value; }
    public Long getPlanId() { return planId; }
    public void setPlanId(Long value) { this.planId = value; }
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
    public BigDecimal getFinancedAmount() { return financedAmount; }
    public void setFinancedAmount(BigDecimal value) { this.financedAmount = value; }
    public BigDecimal getTotalInterest() { return totalInterest; }
    public void setTotalInterest(BigDecimal value) { this.totalInterest = value; }
    public BigDecimal getTotalPayable() { return totalPayable; }
    public void setTotalPayable(BigDecimal value) { this.totalPayable = value; }
    public BigDecimal getPaidAmount() { return paidAmount; }
    public void setPaidAmount(BigDecimal value) { this.paidAmount = value; }
    public int getTermMonths() { return termMonths; }
    public void setTermMonths(int value) { this.termMonths = value; }
    public BigDecimal getMonthlyAmount() { return monthlyAmount; }
    public void setMonthlyAmount(BigDecimal value) { this.monthlyAmount = value; }
    public InstallmentContractStatus getStatus() { return status; }
    public void setStatus(InstallmentContractStatus value) { this.status = value; }
    public String getNote() { return note; }
    public void setNote(String value) { this.note = value; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long value) { this.createdBy = value; }
    public Long getApprovedBy() { return approvedBy; }
    public void setApprovedBy(Long value) { this.approvedBy = value; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime value) { this.createdAt = value; }
    public LocalDateTime getApprovedAt() { return approvedAt; }
    public void setApprovedAt(LocalDateTime value) { this.approvedAt = value; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime value) { this.updatedAt = value; }
}
