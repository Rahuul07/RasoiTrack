package com.rasoikatta.rasoitrack.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "mess_closure_deductions",
    uniqueConstraints = @UniqueConstraint(
        name = "uq_closure_customer_date",
        columnNames = {"mess_closure_id", "customer_id", "closure_date"}
    )
)
public class MessClosureDeduction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "closure_deduction_id")
    private Long closureDeductionId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "mess_closure_id", nullable = false)
    private MessClosure messClosure;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id", nullable = false)
    private User customer;

    @Column(name = "closure_date", nullable = false)
    private LocalDate closureDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "bill_id")
    private MonthlyBill monthlyBill;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "version_id")
    private BillVersion billVersion;

    @Column(name = "deduction_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal deductionAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "deduction_status", nullable = false, length = 20)
    private DeductionStatus deductionStatus = DeductionStatus.PENDING;

    @Column(name = "initial_notification_sent", nullable = false)
    private Boolean initialNotificationSent = false;

    @Column(name = "applied_notification_sent", nullable = false)
    private Boolean appliedNotificationSent = false;

    @Column(name = "applied_at")
    private LocalDateTime appliedAt;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    public enum DeductionStatus { PENDING, APPLIED, CANCELLED, NOT_ELIGIBLE }

    public Long getClosureDeductionId() { return closureDeductionId; }
    public MessClosure getMessClosure() { return messClosure; }
    public void setMessClosure(MessClosure messClosure) { this.messClosure = messClosure; }
    public User getCustomer() { return customer; }
    public void setCustomer(User customer) { this.customer = customer; }
    public LocalDate getClosureDate() { return closureDate; }
    public void setClosureDate(LocalDate closureDate) { this.closureDate = closureDate; }
    public MonthlyBill getMonthlyBill() { return monthlyBill; }
    public void setMonthlyBill(MonthlyBill monthlyBill) { this.monthlyBill = monthlyBill; }
    public BillVersion getBillVersion() { return billVersion; }
    public void setBillVersion(BillVersion billVersion) { this.billVersion = billVersion; }
    public BigDecimal getDeductionAmount() { return deductionAmount; }
    public void setDeductionAmount(BigDecimal deductionAmount) { this.deductionAmount = deductionAmount; }
    public DeductionStatus getDeductionStatus() { return deductionStatus; }
    public void setDeductionStatus(DeductionStatus deductionStatus) { this.deductionStatus = deductionStatus; }
    public Boolean getInitialNotificationSent() { return initialNotificationSent; }
    public void setInitialNotificationSent(Boolean initialNotificationSent) { this.initialNotificationSent = initialNotificationSent; }
    public Boolean getAppliedNotificationSent() { return appliedNotificationSent; }
    public void setAppliedNotificationSent(Boolean appliedNotificationSent) { this.appliedNotificationSent = appliedNotificationSent; }
    public LocalDateTime getAppliedAt() { return appliedAt; }
    public void setAppliedAt(LocalDateTime appliedAt) { this.appliedAt = appliedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
