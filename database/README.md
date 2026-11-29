# RasoiTrack Database SQL — Reviewed Draft

This package extends the existing `rasoi_track` database. It does not drop or recreate the nine existing tables.

## Before running
- A full backup should exist outside the Git repository.
- Run against a development copy first if possible.
- Run each SQL file once, in the order below. These migration scripts are not safe to repeat.
- Do not run individual files out of order.
- The existing `payments` table is retained; a composite foreign key will additionally ensure that a payment's customer matches the customer on its bill.

## Execution order
1. `01_schema/04_existing_table_changes.sql`
2. `01_schema/02_new_tables.sql`
3. `01_schema/03_foreign_keys.sql`
4. `03_verification/01_verify_schema.sql`

## Eleven new tables
`customer_memberships`, `mess_fee_history`, `meal_prices`, `absence_requests`,
`customer_discontinuations`, `attendance_change_history`, `daily_mess_charges`,
`bill_versions`, `bill_items`, `refunds`, `notifications`.

## Important implementation rules
- Historical financial and attendance rows are protected from cascading deletion.
- A discontinuation row must reference the same customer as its membership.
- Payments, refunds, daily charges and absence deductions must reference a bill belonging to the same customer.
- Daily charge rows store the applicable monthly fee and the exact date-to-date rate period used to calculate the daily amount. The application must select the correct effective fee and period for each charge date.
- Bill versions are immutable snapshots after confirmation. Existing bills are not given fabricated historical item breakdowns.
- Date-range overlap rules, absence eligibility, fee selection, billing calculations, and status transitions must be enforced transactionally by the Spring Boot application.
- Customer account closure should deactivate/anonymize the account as appropriate; do not physically delete historical customer rows.

## Notes
- `CREATE TABLE IF NOT EXISTS` prevents an error if a table exists, but it does not validate whether an existing table has the expected definition. Check before any rerun.
- If any statement fails, stop. Do not blindly continue with later files. Share the exact error so the migration can be repaired safely.
- The SQL schema alone does not implement scheduled bill generation, charge calculation, payment status updates, absence evaluation, refunds, or email delivery. Those are application responsibilities.
