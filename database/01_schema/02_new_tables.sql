USE rasoi_track;

-- Run only after a full backup and review of the schema plan.
-- This creates new tables only. It does not drop or recreate existing tables.

CREATE TABLE IF NOT EXISTS customer_memberships (
    membership_id BIGINT NOT NULL AUTO_INCREMENT,
    customer_id BIGINT NOT NULL,
    joining_date DATE NOT NULL,
    leaving_date DATE NULL,
    membership_status ENUM('ACTIVE','ENDED') NOT NULL DEFAULT 'ACTIVE',
    active_customer_id BIGINT GENERATED ALWAYS AS
        (CASE WHEN membership_status = 'ACTIVE' THEN customer_id ELSE NULL END) STORED,
    remarks VARCHAR(255) NULL,
    created_at TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (membership_id),
    UNIQUE KEY uq_membership_one_active (active_customer_id),
    UNIQUE KEY uq_membership_id_customer (membership_id, customer_id),
    KEY idx_membership_customer_dates (customer_id, joining_date, leaving_date),
    CONSTRAINT chk_membership_dates CHECK
        (leaving_date IS NULL OR leaving_date >= joining_date),
    CONSTRAINT chk_membership_status_date CHECK
        ((membership_status = 'ACTIVE' AND leaving_date IS NULL)
         OR (membership_status = 'ENDED' AND leaving_date IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS mess_fee_history (
    fee_id BIGINT NOT NULL AUTO_INCREMENT,
    monthly_fee DECIMAL(10,2) NOT NULL,
    effective_from DATE NOT NULL,
    effective_until DATE NULL,
    created_by BIGINT NULL,
    created_at TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
    remarks VARCHAR(255) NULL,
    PRIMARY KEY (fee_id),
    UNIQUE KEY uq_mess_fee_effective_from (effective_from),
    KEY idx_mess_fee_effective_dates (effective_from, effective_until),
    CONSTRAINT chk_mess_fee_amount CHECK (monthly_fee >= 0),
    CONSTRAINT chk_mess_fee_dates CHECK
        (effective_until IS NULL OR effective_until >= effective_from)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS meal_prices (
    meal_price_id BIGINT NOT NULL AUTO_INCREMENT,
    meal_type ENUM('BREAKFAST','LUNCH','DINNER') NOT NULL,
    price DECIMAL(10,2) NOT NULL,
    effective_from DATE NOT NULL,
    effective_until DATE NULL,
    created_by BIGINT NULL,
    created_at TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
    remarks VARCHAR(255) NULL,
    PRIMARY KEY (meal_price_id),
    UNIQUE KEY uq_meal_price_start (meal_type, effective_from),
    KEY idx_meal_price_effective_dates (meal_type, effective_from, effective_until),
    CONSTRAINT chk_meal_price_amount CHECK (price >= 0),
    CONSTRAINT chk_meal_price_dates CHECK
        (effective_until IS NULL OR effective_until >= effective_from)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS absence_requests (
    request_id BIGINT NOT NULL AUTO_INCREMENT,
    customer_id BIGINT NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    request_status ENUM('PENDING','APPROVED','REJECTED') NOT NULL DEFAULT 'PENDING',
    reviewed_by BIGINT NULL,
    reviewed_at DATETIME NULL,
    deduction_status ENUM('PENDING','ELIGIBLE','NOT_ELIGIBLE') NOT NULL DEFAULT 'PENDING',
    deduction_amount DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    deduction_bill_id BIGINT NULL,
    evaluated_at DATETIME NULL,
    deduction_reason VARCHAR(255) NULL,
    created_at TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (request_id),
    KEY idx_absence_customer_dates (customer_id, start_date, end_date),
    KEY idx_absence_bill (deduction_bill_id),
    CONSTRAINT chk_absence_exact_three_days CHECK (DATEDIFF(end_date, start_date) = 2),
    CONSTRAINT chk_absence_deduction_amount CHECK (deduction_amount >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS customer_discontinuations (
    discontinuation_id BIGINT NOT NULL AUTO_INCREMENT,
    membership_id BIGINT NOT NULL,
    customer_id BIGINT NOT NULL,
    effective_last_date DATE NOT NULL,
    recorded_by BIGINT NULL,
    reason VARCHAR(255) NULL,
    remarks VARCHAR(255) NULL,
    created_at TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (discontinuation_id),
    UNIQUE KEY uq_discontinuation_membership (membership_id),
    KEY idx_discontinuation_customer_date (customer_id, effective_last_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS attendance_change_history (
    history_id BIGINT NOT NULL AUTO_INCREMENT,
    attendance_id BIGINT NOT NULL,
    old_status ENUM('PRESENT','MISSED') NOT NULL,
    new_status ENUM('PRESENT','MISSED') NOT NULL,
    changed_by BIGINT NULL,
    change_reason VARCHAR(255) NOT NULL,
    changed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (history_id),
    KEY idx_attendance_history_record (attendance_id, changed_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS daily_mess_charges (
    charge_id BIGINT NOT NULL AUTO_INCREMENT,
    bill_id BIGINT NOT NULL,
    customer_id BIGINT NOT NULL,
    charge_date DATE NOT NULL,
    applicable_monthly_fee DECIMAL(10,2) NOT NULL,
    rate_period_start DATE NOT NULL,
    rate_period_end DATE NOT NULL,
    period_day_count SMALLINT UNSIGNED NOT NULL,
    daily_amount DECIMAL(10,2) NOT NULL,
    created_at TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (charge_id),
    UNIQUE KEY uq_daily_charge_bill_date (bill_id, charge_date),
    KEY idx_daily_charge_customer_date (customer_id, charge_date),
    CONSTRAINT chk_daily_charge_fee CHECK (applicable_monthly_fee >= 0),
    CONSTRAINT chk_daily_charge_days CHECK (period_day_count > 0),
    CONSTRAINT chk_daily_charge_amount CHECK (daily_amount >= 0),
    CONSTRAINT chk_daily_charge_period CHECK
        (rate_period_end >= rate_period_start
         AND period_day_count = DATEDIFF(rate_period_end, rate_period_start) + 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS bill_versions (
    version_id BIGINT NOT NULL AUTO_INCREMENT,
    bill_id BIGINT NOT NULL,
    version_number INT UNSIGNED NOT NULL,
    version_status ENUM('DRAFT','CONFIRMED','SUPERSEDED') NOT NULL DEFAULT 'DRAFT',
    confirmed_bill_id BIGINT GENERATED ALWAYS AS
        (CASE WHEN version_status = 'CONFIRMED' THEN bill_id ELSE NULL END) STORED,
    total_before_deductions DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    total_deductions DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    grand_total DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    change_reason VARCHAR(255) NULL,
    created_by BIGINT NULL,
    confirmed_by BIGINT NULL,
    created_at TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
    confirmed_at DATETIME NULL,
    PRIMARY KEY (version_id),
    UNIQUE KEY uq_bill_version_number (bill_id, version_number),
    UNIQUE KEY uq_bill_one_confirmed_version (confirmed_bill_id),
    CONSTRAINT chk_bill_version_totals CHECK
        (total_before_deductions >= 0 AND total_deductions >= 0 AND grand_total >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS bill_items (
    bill_item_id BIGINT NOT NULL AUTO_INCREMENT,
    version_id BIGINT NOT NULL,
    item_type ENUM('MONTHLY_FEE','DAILY_MESS_CHARGE','EXTRA_ITEM','PREVIOUS_BALANCE',
                   'ABSENCE_DEDUCTION','MEAL_CHARGE','OTHER_ADJUSTMENT') NOT NULL,
    description VARCHAR(255) NOT NULL,
    quantity DECIMAL(10,3) NOT NULL DEFAULT 1.000,
    unit_price DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    total_amount DECIMAL(10,2) NOT NULL,
    service_date DATE NULL,
    source_type VARCHAR(50) NULL,
    source_id BIGINT NULL,
    created_at TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (bill_item_id),
    KEY idx_bill_items_version (version_id),
    KEY idx_bill_items_source (source_type, source_id),
    CONSTRAINT chk_bill_item_quantity CHECK (quantity > 0),
    CONSTRAINT chk_bill_item_amount_sign CHECK
        ((item_type = 'ABSENCE_DEDUCTION' AND total_amount <= 0)
         OR (item_type <> 'ABSENCE_DEDUCTION' AND total_amount >= 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS refunds (
    refund_id BIGINT NOT NULL AUTO_INCREMENT,
    customer_id BIGINT NOT NULL,
    bill_id BIGINT NOT NULL,
    refund_amount DECIMAL(10,2) NOT NULL,
    refund_method ENUM('CASH','UPI','BANK_TRANSFER','OTHER') NOT NULL,
    refund_date DATETIME NULL,
    refund_status ENUM('PENDING','COMPLETED','CANCELLED') NOT NULL DEFAULT 'PENDING',
    reason VARCHAR(255) NOT NULL,
    processed_by BIGINT NULL,
    created_at TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (refund_id),
    KEY idx_refunds_customer_date (customer_id, refund_date),
    KEY idx_refunds_bill (bill_id),
    CONSTRAINT chk_refund_amount CHECK (refund_amount > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS notifications (
    notification_id BIGINT NOT NULL AUTO_INCREMENT,
    recipient_user_id BIGINT NOT NULL,
    title VARCHAR(150) NOT NULL,
    message TEXT NOT NULL,
    notification_type ENUM('BILL','PAYMENT','ATTENDANCE','ABSENCE','REFUND','SYSTEM','GENERAL') NOT NULL DEFAULT 'GENERAL',
    related_entity_type VARCHAR(50) NULL,
    related_entity_id BIGINT NULL,
    is_read TINYINT(1) NOT NULL DEFAULT 0,
    read_at DATETIME NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (notification_id),
    KEY idx_notifications_recipient_read_date (recipient_user_id, is_read, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
