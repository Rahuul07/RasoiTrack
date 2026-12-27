RASOITRACK - EMERGENCY FULL-DAY MESS CLOSURE MODULE
====================================================

This package contains ONLY the new and updated files for the emergency mess-closure feature.
It was prepared against the backend ZIP supplied for this task.

1. FILE INSTALLATION
--------------------
Copy the contents of the "backend" folder in this package into:
C:\RasoiTrack\backend

Allow Windows to replace the four existing files when prompted. New files will be added.
Do not replace any other project files.

New Java files:
- entity/MessClosure.java
- entity/MessClosureDeduction.java
- repository/MessClosureRepository.java
- repository/MessClosureDeductionRepository.java
- dto/CreateMessClosureRequest.java
- service/MessClosureService.java
- controller/OwnerMessClosureController.java

Updated Java files:
- entity/BillItem.java
- repository/BillItemRepository.java
- service/AbsenceDeductionService.java
- service/MonthlyBillService.java

2. DATABASE MIGRATION
---------------------
Open MySQL Workbench and select the rasoi_track schema. Open and run:
database/emergency_mess_closure.sql

The migration creates:
- mess_closures
- mess_closure_deductions

It does not update existing bills, payments, memberships, attendance, or customer records.
No existing bill item rows are rewritten.

3. IMPLEMENTED BEHAVIOUR
------------------------
- Owner can record a full-day closure for one or multiple consecutive dates (maximum 31 days per request).
- Every CUSTOMER whose membership covers a closure date is included, regardless of attendance or absence requests.
- The daily deduction is monthlyFee / actual inclusive billing-period day count, rounded to 2 decimals.
- Each closure date is represented separately for each eligible customer.
- Only a DRAFT monthly bill version is changed. CONFIRMED and PAID bills are never edited.
- If no covering bill or no DRAFT version exists, that customer/date remains PENDING.
- Pending rows are retried automatically when a new monthly bill draft is created, and can also be retried by the Owner API.
- Absence and mess-closure deductions share one cap: their combined amount cannot exceed that bill's monthly mess fee.
- Brevo email and in-app notification are sent to each eligible customer. Pending rows receive a pending notice; when later applied, an update is sent.
- Closure cancellation is allowed only while every applied deduction is still in a DRAFT version. The draft item is removed and bill totals are recalculated. A correction notification/email is sent.
- A cancelled closure cannot be reactivated; create a new closure record if required.

4. BUILD
--------
PowerShell:
cd C:\RasoiTrack\backend
.\mvnw.cmd clean test

Then:
.\mvnw.cmd spring-boot:run

Do not proceed to API tests until the build and backend startup succeed.

5. OWNER API TESTS
------------------
Use the Owner JWT as:
Authorization: Bearer OWNER_JWT
Content-Type: application/json

A. List closures
GET http://localhost:8080/api/owner/mess-closures

B. Create a closure
POST http://localhost:8080/api/owner/mess-closures
Body:
{
  "startDate": "YYYY-MM-DD",
  "endDate": "YYYY-MM-DD",
  "reason": "Emergency mess closure"
}

Choose dates that are genuinely covered by at least one customer's membership. For an immediate deduction test, also choose a date covered by a MONTHLY bill that currently has exactly one DRAFT bill version. The API creates customer/date deduction rows for every eligible membership.

Expected response fields:
- closureId
- eligibleCustomerDays
- appliedCustomerDays
- pendingCustomerDays
- notEligibleCustomerDays
- totalDeductionApplied

If a bill is confirmed or paid, the expected result is PENDING, not a modification of that bill.

C. Retry pending deductions
POST http://localhost:8080/api/owner/mess-closures/process-pending

This is safe to repeat. It only attempts rows still marked PENDING and only attaches them to DRAFT bill versions.

D. List and verify
GET http://localhost:8080/api/owner/mess-closures

E. Cancel while all applied deductions are still in DRAFT
PATCH http://localhost:8080/api/owner/mess-closures/CLOSURE_ID/cancel

Expected:
status = CANCELLED
Draft deduction items removed and draft totals restored.
A correction notification/email is sent.

F. Confirmed-bill protection
After a closure deduction has been applied and the related bill version is CONFIRMED, attempting cancellation must return HTTP 409. Do not use an important real closure for this negative test.

6. MYSQL VERIFICATION QUERIES
-----------------------------
SELECT *
FROM mess_closures
ORDER BY mess_closure_id DESC;

SELECT
    closure_deduction_id,
    mess_closure_id,
    customer_id,
    closure_date,
    bill_id,
    version_id,
    deduction_amount,
    deduction_status,
    initial_notification_sent,
    applied_notification_sent
FROM mess_closure_deductions
ORDER BY closure_deduction_id DESC;

SELECT
    bi.bill_item_id,
    bi.version_id,
    bi.item_type,
    bi.description,
    bi.unit_price,
    bi.total_amount,
    bi.service_date,
    bi.source_type,
    bi.source_id
FROM bill_items bi
WHERE bi.item_type IN ('ABSENCE_DEDUCTION', 'MESS_CLOSURE_DEDUCTION')
ORDER BY bi.bill_item_id DESC;

SELECT
    bv.version_id,
    bv.bill_id,
    bv.version_status,
    bv.total_before_deductions,
    bv.total_deductions,
    bv.grand_total
FROM bill_versions bv
ORDER BY bv.version_id DESC;

7. IMPORTANT TEST SAFETY
------------------------
Do not change or manually insert fake payments, attendance, memberships, or confirmed bills for this test.
Use a real eligible customer/date and review the email recipient before creating a test closure.
If no suitable DRAFT bill exists, PENDING is the correct result. Generate a legitimate DRAFT bill through the existing Owner workflow, then call process-pending.
