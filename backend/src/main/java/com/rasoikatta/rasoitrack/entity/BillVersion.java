package com.rasoikatta.rasoitrack.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "bill_versions",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uq_bill_version_number",
            columnNames = {"bill_id", "version_number"}
        )
    }
)
public class BillVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "version_id")
    private Long versionId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "bill_id", nullable = false)
    private MonthlyBill monthlyBill;

    @Column(name = "version_number", nullable = false)
    private Integer versionNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "version_status", nullable = false)
    private VersionStatus versionStatus = VersionStatus.DRAFT;

    @Column(
        name = "total_before_deductions",
        nullable = false,
        precision = 10,
        scale = 2
    )
    private BigDecimal totalBeforeDeductions = BigDecimal.ZERO;

    @Column(
        name = "total_deductions",
        nullable = false,
        precision = 10,
        scale = 2
    )
    private BigDecimal totalDeductions = BigDecimal.ZERO;

    @Column(
        name = "grand_total",
        nullable = false,
        precision = 10,
        scale = 2
    )
    private BigDecimal grandTotal = BigDecimal.ZERO;

    @Column(name = "change_reason")
    private String changeReason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "confirmed_by")
    private User confirmedBy;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "confirmed_at", insertable = false, updatable = false)
    private LocalDateTime confirmedAt;

    public enum VersionStatus {
        DRAFT,
        CONFIRMED,
        SUPERSEDED
    }

    public Long getVersionId() {
        return versionId;
    }

    public void setVersionId(Long versionId) {
        this.versionId = versionId;
    }

    public MonthlyBill getMonthlyBill() {
        return monthlyBill;
    }

    public void setMonthlyBill(MonthlyBill monthlyBill) {
        this.monthlyBill = monthlyBill;
    }

    public Integer getVersionNumber() {
        return versionNumber;
    }

    public void setVersionNumber(Integer versionNumber) {
        this.versionNumber = versionNumber;
    }

    public VersionStatus getVersionStatus() {
        return versionStatus;
    }

    public void setVersionStatus(VersionStatus versionStatus) {
        this.versionStatus = versionStatus;
    }

    public BigDecimal getTotalBeforeDeductions() {
        return totalBeforeDeductions;
    }

    public void setTotalBeforeDeductions(BigDecimal totalBeforeDeductions) {
        this.totalBeforeDeductions = totalBeforeDeductions;
    }

    public BigDecimal getTotalDeductions() {
        return totalDeductions;
    }

    public void setTotalDeductions(BigDecimal totalDeductions) {
        this.totalDeductions = totalDeductions;
    }

    public BigDecimal getGrandTotal() {
        return grandTotal;
    }

    public void setGrandTotal(BigDecimal grandTotal) {
        this.grandTotal = grandTotal;
    }

    public String getChangeReason() {
        return changeReason;
    }

    public void setChangeReason(String changeReason) {
        this.changeReason = changeReason;
    }

    public User getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(User createdBy) {
        this.createdBy = createdBy;
    }

    public User getConfirmedBy() {
        return confirmedBy;
    }

    public void setConfirmedBy(User confirmedBy) {
        this.confirmedBy = confirmedBy;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getConfirmedAt() {
        return confirmedAt;
    }
}