USE rasoi_track;

CREATE TABLE payment_allocations (
    allocation_id BIGINT NOT NULL AUTO_INCREMENT,
    payment_id BIGINT NOT NULL,
    bill_id BIGINT NOT NULL,
    allocated_amount DECIMAL(10,2) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (allocation_id),

    CONSTRAINT uq_payment_bill_allocation
        UNIQUE (payment_id, bill_id),

    CONSTRAINT chk_allocated_amount_positive
        CHECK (allocated_amount > 0),

    CONSTRAINT fk_allocation_payment
        FOREIGN KEY (payment_id)
        REFERENCES payments(payment_id),

    CONSTRAINT fk_allocation_bill
        FOREIGN KEY (bill_id)
        REFERENCES monthly_bills(bill_id),

    INDEX idx_allocation_bill (bill_id),
    INDEX idx_allocation_payment (payment_id)
);

-- Preserve existing payment history.
-- Each existing payment is initially allocated to its original bill.

INSERT INTO payment_allocations (
    payment_id,
    bill_id,
    allocated_amount
)
SELECT
    payment_id,
    bill_id,
    amount_paid
FROM payments;

USE rasoi_track;

SELECT * FROM payment_allocations;