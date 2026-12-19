
package com.rasoikatta.rasoitrack.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "daily_mess_charges",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uq_daily_charge_bill_date",
            columnNames = {"bill_id", "charge_date"}
        )
    }
)
public class DailyMessCharge {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "charge_id")
    private Long chargeId;

    // Link to the monthly bill using bill_id.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
        name = "bill_id",
        referencedColumnName = "bill_id",
        nullable = false
    )
    private MonthlyBill bill;

    // Stored separately because the database uses a composite foreign key.
    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Column(name = "charge_date", nullable = false)
    private LocalDate chargeDate;

    @Column(
        name = "applicable_monthly_fee",
        nullable = false,
        precision = 10,
        scale = 2
    )
    private BigDecimal applicableMonthlyFee;

    @Column(name = "rate_period_start", nullable = false)
    private LocalDate ratePeriodStart;

    @Column(name = "rate_period_end", nullable = false)
    private LocalDate ratePeriodEnd;

    @Column(name = "period_day_count", nullable = false)
    private Integer periodDayCount;

    @Column(
        name = "daily_amount",
        nullable = false,
        precision = 10,
        scale = 2
    )
    private BigDecimal dailyAmount;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    public Long getChargeId() {
        return chargeId;
    }

    public void setChargeId(Long chargeId) {
        this.chargeId = chargeId;
    }

    public MonthlyBill getBill() {
        return bill;
    }

    public void setBill(MonthlyBill bill) {
        this.bill = bill;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Long customerId) {
        this.customerId = customerId;
    }

    public LocalDate getChargeDate() {
        return chargeDate;
    }

    public void setChargeDate(LocalDate chargeDate) {
        this.chargeDate = chargeDate;
    }

    public BigDecimal getApplicableMonthlyFee() {
        return applicableMonthlyFee;
    }

    public void setApplicableMonthlyFee(BigDecimal applicableMonthlyFee) {
        this.applicableMonthlyFee = applicableMonthlyFee;
    }

    public LocalDate getRatePeriodStart() {
        return ratePeriodStart;
    }

    public void setRatePeriodStart(LocalDate ratePeriodStart) {
        this.ratePeriodStart = ratePeriodStart;
    }

    public LocalDate getRatePeriodEnd() {
        return ratePeriodEnd;
    }

    public void setRatePeriodEnd(LocalDate ratePeriodEnd) {
        this.ratePeriodEnd = ratePeriodEnd;
    }

    public Integer getPeriodDayCount() {
        return periodDayCount;
    }

    public void setPeriodDayCount(Integer periodDayCount) {
        this.periodDayCount = periodDayCount;
    }

    public BigDecimal getDailyAmount() {
        return dailyAmount;
    }

    public void setDailyAmount(BigDecimal dailyAmount) {
        this.dailyAmount = dailyAmount;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
