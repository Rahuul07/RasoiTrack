USE rasoi_track;
CREATE TABLE bill_balance_transfers (
    transfer_id BIGINT NOT NULL AUTO_INCREMENT,
    source_bill_id BIGINT NOT NULL,
    destination_bill_id BIGINT NOT NULL,
    transferred_amount DECIMAL(10, 2) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (transfer_id),

    UNIQUE KEY uq_balance_transfer_source (source_bill_id),
    KEY idx_balance_transfer_destination (destination_bill_id),

    CONSTRAINT fk_balance_transfer_source
        FOREIGN KEY (source_bill_id)
        REFERENCES monthly_bills (bill_id),

    CONSTRAINT fk_balance_transfer_destination
        FOREIGN KEY (destination_bill_id)
        REFERENCES monthly_bills (bill_id),

    CONSTRAINT chk_balance_transfer_positive
        CHECK (transferred_amount > 0),

    CONSTRAINT chk_balance_transfer_different_bills
        CHECK (source_bill_id <> destination_bill_id)
) ENGINE=InnoDB;
