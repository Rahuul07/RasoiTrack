USE rasoi_track;

-- Run after 02_new_tables.sql and 04_existing_table_changes.sql.
-- Historical records are protected: no cascading deletes are used.

ALTER TABLE customer_memberships
  ADD CONSTRAINT fk_memberships_customer
  FOREIGN KEY (customer_id) REFERENCES users(user_id)
  ON UPDATE RESTRICT ON DELETE RESTRICT;

ALTER TABLE mess_fee_history
  ADD CONSTRAINT fk_mess_fee_created_by
  FOREIGN KEY (created_by) REFERENCES users(user_id)
  ON UPDATE RESTRICT ON DELETE SET NULL;

ALTER TABLE meal_prices
  ADD CONSTRAINT fk_meal_prices_created_by
  FOREIGN KEY (created_by) REFERENCES users(user_id)
  ON UPDATE RESTRICT ON DELETE SET NULL;

ALTER TABLE absence_requests
  ADD CONSTRAINT fk_absence_customer
  FOREIGN KEY (customer_id) REFERENCES users(user_id)
  ON UPDATE RESTRICT ON DELETE RESTRICT,
  ADD CONSTRAINT fk_absence_reviewer
  FOREIGN KEY (reviewed_by) REFERENCES users(user_id)
  ON UPDATE RESTRICT ON DELETE SET NULL,
  ADD CONSTRAINT fk_absence_deduction_bill_customer
  FOREIGN KEY (deduction_bill_id, customer_id)
  REFERENCES monthly_bills(bill_id, customer_id)
  ON UPDATE RESTRICT ON DELETE RESTRICT;

ALTER TABLE customer_discontinuations
  ADD CONSTRAINT fk_discontinuations_membership_customer
  FOREIGN KEY (membership_id, customer_id)
  REFERENCES customer_memberships(membership_id, customer_id)
  ON UPDATE RESTRICT ON DELETE RESTRICT,
  ADD CONSTRAINT fk_discontinuations_customer
  FOREIGN KEY (customer_id) REFERENCES users(user_id)
  ON UPDATE RESTRICT ON DELETE RESTRICT,
  ADD CONSTRAINT fk_discontinuations_recorder
  FOREIGN KEY (recorded_by) REFERENCES users(user_id)
  ON UPDATE RESTRICT ON DELETE SET NULL;

ALTER TABLE attendance_change_history
  ADD CONSTRAINT fk_attendance_history_attendance
  FOREIGN KEY (attendance_id) REFERENCES meal_attendance(attendance_id)
  ON UPDATE RESTRICT ON DELETE RESTRICT,
  ADD CONSTRAINT fk_attendance_history_changed_by
  FOREIGN KEY (changed_by) REFERENCES users(user_id)
  ON UPDATE RESTRICT ON DELETE SET NULL;

ALTER TABLE daily_mess_charges
  ADD CONSTRAINT fk_daily_charges_bill_customer
  FOREIGN KEY (bill_id, customer_id)
  REFERENCES monthly_bills(bill_id, customer_id)
  ON UPDATE RESTRICT ON DELETE RESTRICT;

ALTER TABLE bill_versions
  ADD CONSTRAINT fk_bill_versions_bill
  FOREIGN KEY (bill_id) REFERENCES monthly_bills(bill_id)
  ON UPDATE RESTRICT ON DELETE RESTRICT,
  ADD CONSTRAINT fk_bill_versions_created_by
  FOREIGN KEY (created_by) REFERENCES users(user_id)
  ON UPDATE RESTRICT ON DELETE SET NULL,
  ADD CONSTRAINT fk_bill_versions_confirmed_by
  FOREIGN KEY (confirmed_by) REFERENCES users(user_id)
  ON UPDATE RESTRICT ON DELETE SET NULL;

ALTER TABLE bill_items
  ADD CONSTRAINT fk_bill_items_version
  FOREIGN KEY (version_id) REFERENCES bill_versions(version_id)
  ON UPDATE RESTRICT ON DELETE RESTRICT;

ALTER TABLE refunds
  ADD CONSTRAINT fk_refunds_customer
  FOREIGN KEY (customer_id) REFERENCES users(user_id)
  ON UPDATE RESTRICT ON DELETE RESTRICT,
  ADD CONSTRAINT fk_refunds_bill_customer
  FOREIGN KEY (bill_id, customer_id)
  REFERENCES monthly_bills(bill_id, customer_id)
  ON UPDATE RESTRICT ON DELETE RESTRICT,
  ADD CONSTRAINT fk_refunds_processor
  FOREIGN KEY (processed_by) REFERENCES users(user_id)
  ON UPDATE RESTRICT ON DELETE SET NULL;

ALTER TABLE notifications
  ADD CONSTRAINT fk_notifications_recipient
  FOREIGN KEY (recipient_user_id) REFERENCES users(user_id)
  ON UPDATE RESTRICT ON DELETE RESTRICT;

-- Ensure each recorded payment belongs to the same customer as its bill.
-- Existing single-column foreign keys are retained as additional safeguards.
ALTER TABLE payments
  ADD CONSTRAINT fk_payments_bill_customer
  FOREIGN KEY (bill_id, customer_id)
  REFERENCES monthly_bills(bill_id, customer_id)
  ON UPDATE RESTRICT ON DELETE RESTRICT;
