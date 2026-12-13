
package com.rasoikatta.rasoitrack.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "customer_discontinuations")
public class CustomerDiscontinuation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "discontinuation_id")
    private Long discontinuationId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(
            name = "membership_id",
            referencedColumnName = "membership_id",
            nullable = false
        ),
        @JoinColumn(
            name = "customer_id",
            referencedColumnName = "customer_id",
            nullable = false
        )
    })
    private CustomerMembership membership;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
        name = "customer_id",
        referencedColumnName = "user_id",
        insertable = false,
        updatable = false
    )
    private User customer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recorded_by")
    private User recordedBy;

    @Column(name = "effective_last_date", nullable = false)
    private LocalDate effectiveLastDate;

    @Column(name = "reason")
    private String reason;

    @Column(name = "remarks")
    private String remarks;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    public Long getDiscontinuationId() {
        return discontinuationId;
    }

    public CustomerMembership getMembership() {
        return membership;
    }

    public void setMembership(CustomerMembership membership) {
        this.membership = membership;
    }

    public User getCustomer() {
        return customer;
    }

    public User getRecordedBy() {
        return recordedBy;
    }

    public void setRecordedBy(User recordedBy) {
        this.recordedBy = recordedBy;
    }

    public LocalDate getEffectiveLastDate() {
        return effectiveLastDate;
    }

    public void setEffectiveLastDate(LocalDate effectiveLastDate) {
        this.effectiveLastDate = effectiveLastDate;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public String getRemarks() {
        return remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
