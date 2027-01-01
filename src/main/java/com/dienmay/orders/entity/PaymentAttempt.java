package com.dienmay.orders.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "payment_attempt")
public class PaymentAttempt {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private CustomerOrder order;

    @Column(name = "provider", nullable = false, length = 24)
    private String provider;

    @Column(name = "txn_ref", nullable = false, length = 64, unique = true)
    private String txnRef;

    @Column(name = "amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(name = "currency", nullable = false, length = 8)
    private String currency = "VND";

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private PaymentAttemptStatus status;

    @Column(name = "response_code", length = 16)
    private String responseCode;

    @Column(name = "transaction_status", length = 16)
    private String transactionStatus;

    @Column(name = "provider_txn_no", length = 64)
    private String providerTxnNo;

    @Column(name = "bank_code", length = 32)
    private String bankCode;

    @Column(name = "pay_date", length = 20)
    private String payDate;

    @Column(name = "vnp_create_date", length = 20)
    private String vnpCreateDate;

    @Column(name = "failure_reason", length = 255)
    private String failureReason;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    public Long getId() { return id; }
    public CustomerOrder getOrder() { return order; }
    public void setOrder(CustomerOrder value) { this.order = value; }
    public String getProvider() { return provider; }
    public void setProvider(String value) { this.provider = value; }
    public String getTxnRef() { return txnRef; }
    public void setTxnRef(String value) { this.txnRef = value; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal value) { this.amount = value; }
    public String getCurrency() { return currency; }
    public void setCurrency(String value) { this.currency = value; }
    public PaymentAttemptStatus getStatus() { return status; }
    public void setStatus(PaymentAttemptStatus value) { this.status = value; }
    public String getResponseCode() { return responseCode; }
    public void setResponseCode(String value) { this.responseCode = value; }
    public String getTransactionStatus() { return transactionStatus; }
    public void setTransactionStatus(String value) { this.transactionStatus = value; }
    public String getProviderTxnNo() { return providerTxnNo; }
    public void setProviderTxnNo(String value) { this.providerTxnNo = value; }
    public String getBankCode() { return bankCode; }
    public void setBankCode(String value) { this.bankCode = value; }
    public String getPayDate() { return payDate; }
    public void setPayDate(String value) { this.payDate = value; }
    public String getVnpCreateDate() { return vnpCreateDate; }
    public void setVnpCreateDate(String value) { this.vnpCreateDate = value; }
    public String getFailureReason() { return failureReason; }
    public void setFailureReason(String value) { this.failureReason = value; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public void setExpiresAt(LocalDateTime value) { this.expiresAt = value; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime value) { this.createdAt = value; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime value) { this.updatedAt = value; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime value) { this.completedAt = value; }
}
