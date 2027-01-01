package com.dienmay.sales.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "installment_schedule")
public class InstallmentSchedule {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "contract_id", nullable = false)
    private Long contractId;

    @Column(name = "installment_no", nullable = false)
    private int installmentNo;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Column(name = "due_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal dueAmount;

    @Column(name = "paid_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal paidAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private InstallmentScheduleStatus status;

    @Column(name = "payment_method", length = 16)
    private String paymentMethod;

    @Column(name = "payment_ref", length = 100)
    private String paymentRef;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "collected_by")
    private Long collectedBy;

    public Long getId() { return id; }
    public Long getContractId() { return contractId; }
    public void setContractId(Long value) { this.contractId = value; }
    public int getInstallmentNo() { return installmentNo; }
    public void setInstallmentNo(int value) { this.installmentNo = value; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate value) { this.dueDate = value; }
    public BigDecimal getDueAmount() { return dueAmount; }
    public void setDueAmount(BigDecimal value) { this.dueAmount = value; }
    public BigDecimal getPaidAmount() { return paidAmount; }
    public void setPaidAmount(BigDecimal value) { this.paidAmount = value; }
    public InstallmentScheduleStatus getStatus() { return status; }
    public void setStatus(InstallmentScheduleStatus value) { this.status = value; }
    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String value) { this.paymentMethod = value; }
    public String getPaymentRef() { return paymentRef; }
    public void setPaymentRef(String value) { this.paymentRef = value; }
    public LocalDateTime getPaidAt() { return paidAt; }
    public void setPaidAt(LocalDateTime value) { this.paidAt = value; }
    public Long getCollectedBy() { return collectedBy; }
    public void setCollectedBy(Long value) { this.collectedBy = value; }
}
