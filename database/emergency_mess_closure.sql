-- RasoiTrack: Emergency full-day mess closure deductions
-- Run once in MySQL Workbench after selecting the rasoi_track schema.
-- Existing confirmed/paid bill records are not modified by this migration.

CREATE TABLE IF NOT EXISTS mess_closures (
    mess_closure_id BIGINT NOT NULL AUTO_INCREMENT,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    reason VARCHAR(500) NOT NULL,
    closure_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_by BIGINT NOT NULL,
    cancelled_by BIGINT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    cancelled_at DATETIME NULL,
    PRIMARY KEY (mess_closure_id),
    KEY idx_mess_closures_dates (start_date, end_date),
    KEY idx_mess_closures_status (closure_status),
    CONSTRAINT fk_mess_closures_created_by
        FOREIGN KEY (created_by) REFERENCES users(user_id),
    CONSTRAINT fk_mess_closures_cancelled_by
        FOREIGN KEY (cancelled_by) REFERENCES users(user_id),
    CONSTRAINT chk_mess_closures_dates CHECK (end_date >= start_date)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS mess_closure_deductions (
    closure_deduction_id BIGINT NOT NULL AUTO_INCREMENT,
    mess_closure_id BIGINT NOT NULL,
    customer_id BIGINT NOT NULL,
    closure_date DATE NOT NULL,
    bill_id BIGINT NULL,
    version_id BIGINT NULL,
    deduction_amount DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    deduction_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    initial_notification_sent TINYINT(1) NOT NULL DEFAULT 0,
    applied_notification_sent TINYINT(1) NOT NULL DEFAULT 0,
    applied_at DATETIME NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (closure_deduction_id),
    UNIQUE KEY uq_closure_customer_date
        (mess_closure_id, customer_id, closure_date),
    KEY idx_closure_deductions_status (deduction_status),
    KEY idx_closure_deductions_bill (bill_id, version_id),
    CONSTRAINT fk_closure_deductions_closure
        FOREIGN KEY (mess_closure_id) REFERENCES mess_closures(mess_closure_id),
    CONSTRAINT fk_closure_deductions_customer
        FOREIGN KEY (customer_id) REFERENCES users(user_id),
    CONSTRAINT fk_closure_deductions_bill
        FOREIGN KEY (bill_id) REFERENCES monthly_bills(bill_id),
    CONSTRAINT fk_closure_deductions_version
        FOREIGN KEY (version_id) REFERENCES bill_versions(version_id),
    CONSTRAINT chk_closure_deduction_amount CHECK (deduction_amount >= 0)
) ENGINE=InnoDB;
