
package com.rasoikatta.rasoitrack.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "bill_balance_transfers",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uq_balance_transfer_source",
            columnNames = {"source_bill_id"}
        )
    }
)
public class BillBalanceTransfer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "transfer_id")
    private Long transferId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_bill_id", nullable = false)
    private MonthlyBill sourceBill;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "destination_bill_id", nullable = false)
    private MonthlyBill destinationBill;

    @Column(
        name = "transferred_amount",
        nullable = false,
        precision = 10,
        scale = 2
    )
    private BigDecimal transferredAmount;

    @Column(
        name = "created_at",
        insertable = false,
        updatable = false
    )
    private LocalDateTime createdAt;

    public Long getTransferId() {
        return transferId;
    }

    public MonthlyBill getSourceBill() {
        return sourceBill;
    }

    public void setSourceBill(MonthlyBill sourceBill) {
        this.sourceBill = sourceBill;
    }

    public MonthlyBill getDestinationBill() {
        return destinationBill;
    }

    public void setDestinationBill(MonthlyBill destinationBill) {
        this.destinationBill = destinationBill;
    }

    public BigDecimal getTransferredAmount() {
        return transferredAmount;
    }

    public void setTransferredAmount(BigDecimal transferredAmount) {
        this.transferredAmount = transferredAmount;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
