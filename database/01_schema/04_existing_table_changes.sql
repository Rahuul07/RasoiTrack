USE rasoi_track;

-- Run once. Existing rows receive bill_status='CONFIRMED'.
-- New bill rows default to DRAFT.
ALTER TABLE monthly_bills
  ADD COLUMN bill_type ENUM('MONTHLY','FINAL_SETTLEMENT') NOT NULL DEFAULT 'MONTHLY'
    AFTER customer_id,
  ADD COLUMN bill_status ENUM('DRAFT','CONFIRMED','VOID') NOT NULL DEFAULT 'CONFIRMED'
    AFTER payment_status,
  ADD UNIQUE KEY uq_monthly_bill_customer_bill (bill_id, customer_id);

ALTER TABLE monthly_bills
  ALTER COLUMN bill_status SET DEFAULT 'DRAFT';

-- Existing bill rows are not converted into bill_versions because their full
-- historical item breakdown cannot be reconstructed reliably.
-- Payment-to-bill customer consistency is added in 03_foreign_keys.sql.
