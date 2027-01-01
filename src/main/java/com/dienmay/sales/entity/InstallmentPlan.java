package com.dienmay.sales.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "installment_plan")
public class InstallmentPlan {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "code", nullable = false, length = 32, unique = true)
    private String code;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "provider_name", nullable = false, length = 80)
    private String providerName;

    @Column(name = "term_months", nullable = false)
    private int termMonths;

    @Column(name = "min_order_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal minOrderAmount;

    @Column(name = "down_payment_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal downPaymentPercent;

    @Column(name = "monthly_interest_rate", nullable = false, precision = 5, scale = 3)
    private BigDecimal monthlyInterestRate;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    public Long getId() { return id; }
    public String getCode() { return code; }
    public void setCode(String value) { this.code = value; }
    public String getName() { return name; }
    public void setName(String value) { this.name = value; }
    public String getProviderName() { return providerName; }
    public void setProviderName(String value) { this.providerName = value; }
    public int getTermMonths() { return termMonths; }
    public void setTermMonths(int value) { this.termMonths = value; }
    public BigDecimal getMinOrderAmount() { return minOrderAmount; }
    public void setMinOrderAmount(BigDecimal value) { this.minOrderAmount = value; }
    public BigDecimal getDownPaymentPercent() { return downPaymentPercent; }
    public void setDownPaymentPercent(BigDecimal value) { this.downPaymentPercent = value; }
    public BigDecimal getMonthlyInterestRate() { return monthlyInterestRate; }
    public void setMonthlyInterestRate(BigDecimal value) { this.monthlyInterestRate = value; }
    public boolean isActive() { return active; }
    public void setActive(boolean value) { this.active = value; }
}
