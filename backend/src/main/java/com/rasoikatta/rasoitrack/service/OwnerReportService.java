
package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.entity.*;
import com.rasoikatta.rasoitrack.repository.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class OwnerReportService {

    private final UserRepository userRepository;
    private final MealAttendanceRepository attendanceRepository;
    private final MonthlyBillRepository monthlyBillRepository;
    private final BillVersionRepository billVersionRepository;
    private final PaymentRepository paymentRepository;
    private final BillBalanceTransferRepository balanceTransferRepository;

    public OwnerReportService(
            UserRepository userRepository,
            MealAttendanceRepository attendanceRepository,
            MonthlyBillRepository monthlyBillRepository,
            BillVersionRepository billVersionRepository,
            PaymentRepository paymentRepository,
            BillBalanceTransferRepository balanceTransferRepository) {

        this.userRepository = userRepository;
        this.attendanceRepository = attendanceRepository;
        this.monthlyBillRepository = monthlyBillRepository;
        this.billVersionRepository = billVersionRepository;
        this.paymentRepository = paymentRepository;
        this.balanceTransferRepository = balanceTransferRepository;
    }

    public Map<String, Object> getOwnerReports(
            LocalDate startDate,
            LocalDate endDate,
            String ownerEmail) {

        User owner = userRepository.findByEmail(ownerEmail)
                .orElseThrow(() ->
                        new IllegalArgumentException("Owner account not found."));

        if (owner.getRole() != User.Role.OWNER
                || owner.getAccountStatus() != User.AccountStatus.ACTIVE) {
            throw new IllegalArgumentException(
                    "Only an active Owner can access reports.");
        }

        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException(
                    "Start date and end date are required.");
        }

        if (endDate.isBefore(startDate)) {
            throw new IllegalArgumentException(
                    "End date cannot be before start date.");
        }

        // -------------------------------------------------
        // 1. ATTENDANCE REPORT
        // -------------------------------------------------

        List<MealAttendance> attendanceRecords =
                attendanceRepository
                        .findAllByAttendanceDateBetweenOrderByAttendanceDateAscCustomer_UserIdAscMealTypeAsc(
                                startDate, endDate);

        long totalPresent = 0;
        long totalMissed = 0;

        Map<String, Map<String, Long>> attendanceByMealType =
                new LinkedHashMap<>();

        for (MealAttendance.MealType mealType
                : MealAttendance.MealType.values()) {

            Map<String, Long> mealSummary = new LinkedHashMap<>();

            mealSummary.put("present", 0L);
            mealSummary.put("missed", 0L);
            mealSummary.put("total", 0L);

            attendanceByMealType.put(mealType.name(), mealSummary);
        }

        for (MealAttendance record : attendanceRecords) {

            Map<String, Long> mealSummary =
                    attendanceByMealType.get(record.getMealType().name());

            mealSummary.put(
                    "total",
                    mealSummary.get("total") + 1);

            if (record.getAttendanceStatus()
                    == MealAttendance.AttendanceStatus.PRESENT) {

                totalPresent++;

                mealSummary.put(
                        "present",
                        mealSummary.get("present") + 1);

            } else if (record.getAttendanceStatus()
                    == MealAttendance.AttendanceStatus.MISSED) {

                totalMissed++;

                mealSummary.put(
                        "missed",
                        mealSummary.get("missed") + 1);
            }
        }

        Map<String, Object> attendanceReport =
                new LinkedHashMap<>();

        attendanceReport.put(
                "totalRecordedMeals", attendanceRecords.size());
        attendanceReport.put("totalPresent", totalPresent);
        attendanceReport.put("totalMissed", totalMissed);
        attendanceReport.put("attendanceByMealType", attendanceByMealType);

        // -------------------------------------------------
        // 2. BILLING REPORT
        // -------------------------------------------------

        List<MonthlyBill> allBills = monthlyBillRepository.findAll();

        BigDecimal totalBilledAmount = BigDecimal.ZERO;
        BigDecimal totalReceivedForBills = BigDecimal.ZERO;
        BigDecimal totalAmountLeft = BigDecimal.ZERO;

        long confirmedBillCount = 0;

        Map<Long, Map<String, Object>> customerSummaries =
                new TreeMap<>();

        for (MonthlyBill bill : allBills) {

            if (bill.getBillStatus()
                    != MonthlyBill.BillStatus.CONFIRMED) {
                continue;
            }

            if (bill.getBillingStartDate() == null
                    || bill.getBillingEndDate() == null
                    || bill.getBillingStartDate().isAfter(endDate)
                    || bill.getBillingEndDate().isBefore(startDate)) {
                continue;
            }

            BillVersion confirmedVersion =
                    billVersionRepository
                            .findFirstByMonthlyBill_BillIdAndVersionStatusOrderByVersionNumberDesc(
                                    bill.getBillId(),
                                    BillVersion.VersionStatus.CONFIRMED)
                            .orElse(null);

            if (confirmedVersion == null
                    || confirmedVersion.getGrandTotal() == null) {
                continue;
            }

            BigDecimal grandTotal = confirmedVersion.getGrandTotal();

            BigDecimal paymentsReceived =
                    paymentRepository.calculateTotalPaymentsForBill(
                            bill.getBillId());

            if (paymentsReceived == null) {
                paymentsReceived = BigDecimal.ZERO;
            }

            BigDecimal transferredAmount =
                    balanceTransferRepository
                            .calculateTransferredAmountForSourceBill(
                                    bill.getBillId());

            if (transferredAmount == null) {
                transferredAmount = BigDecimal.ZERO;
            }

            // Remove transferred amounts from the source bill's
            // reportable balance so the debt is not counted twice.
            BigDecimal netBilledAmount =
                    grandTotal.subtract(transferredAmount)
                            .max(BigDecimal.ZERO);

            BigDecimal amountLeft = netBilledAmount
                    .subtract(paymentsReceived)
                    .max(BigDecimal.ZERO);

            confirmedBillCount++;

            totalBilledAmount =
                    totalBilledAmount.add(netBilledAmount);

            totalReceivedForBills =
                    totalReceivedForBills.add(paymentsReceived);

            totalAmountLeft =
                    totalAmountLeft.add(amountLeft);

            Long customerId = bill.getCustomer().getUserId();

            Map<String, Object> customerSummary =
                    customerSummaries.computeIfAbsent(
                            customerId,
                            id -> {
                                Map<String, Object> summary =
                                        new LinkedHashMap<>();

                                summary.put("customerId", id);
                                summary.put(
                                        "customerName",
                                        bill.getCustomer().getFullName());

                                summary.put("confirmedBillCount", 0L);
                                summary.put(
                                        "totalBilledAmount",
                                        BigDecimal.ZERO);
                                summary.put(
                                        "totalPaymentsReceived",
                                        BigDecimal.ZERO);
                                summary.put(
                                        "totalTransferredAmount",
                                        BigDecimal.ZERO);
                                summary.put(
                                        "totalAmountLeftToPay",
                                        BigDecimal.ZERO);

                                return summary;
                            });

            customerSummary.put(
                    "confirmedBillCount",
                    (Long) customerSummary.get("confirmedBillCount") + 1);

            customerSummary.put(
                    "totalBilledAmount",
                    ((BigDecimal) customerSummary.get("totalBilledAmount"))
                            .add(netBilledAmount));

            customerSummary.put(
                    "totalPaymentsReceived",
                    ((BigDecimal) customerSummary.get("totalPaymentsReceived"))
                            .add(paymentsReceived));

            customerSummary.put(
                    "totalTransferredAmount",
                    ((BigDecimal) customerSummary.get("totalTransferredAmount"))
                            .add(transferredAmount));

            customerSummary.put(
                    "totalAmountLeftToPay",
                    ((BigDecimal) customerSummary.get("totalAmountLeftToPay"))
                            .add(amountLeft));
        }

        Map<String, Object> billingReport =
                new LinkedHashMap<>();

        billingReport.put("confirmedBillCount", confirmedBillCount);
        billingReport.put("totalBilledAmount", totalBilledAmount);
        billingReport.put("totalPaymentsReceived", totalReceivedForBills);
        billingReport.put("totalAmountLeftToPay", totalAmountLeft);

        billingReport.put(
                "customerSummaries",
                new ArrayList<>(customerSummaries.values()));

        // -------------------------------------------------
        // 3. PAYMENT COLLECTION REPORT
        // -------------------------------------------------

        LocalDateTime paymentStart = startDate.atStartOfDay();

        LocalDateTime paymentEnd =
                endDate.plusDays(1).atStartOfDay().minusNanos(1);

        List<Payment> payments =
                paymentRepository
                        .findAllByPaymentDateBetweenOrderByPaymentDateAsc(
                                paymentStart, paymentEnd);

        BigDecimal totalCollected = BigDecimal.ZERO;

        Map<String, BigDecimal> collectionsByMethod =
                new LinkedHashMap<>();

        Map<String, BigDecimal> collectionsByDate =
                new TreeMap<>();

        for (Payment.PaymentMethod method
                : Payment.PaymentMethod.values()) {

            collectionsByMethod.put(method.name(), BigDecimal.ZERO);
        }

        for (Payment payment : payments) {

            BigDecimal amount = payment.getAmountPaid();

            if (amount == null) {
                continue;
            }

            totalCollected = totalCollected.add(amount);

            String method = payment.getPaymentMethod().name();

            collectionsByMethod.put(
                    method,
                    collectionsByMethod.get(method).add(amount));

            String paymentDate =
                    payment.getPaymentDate().toLocalDate().toString();

            collectionsByDate.merge(
                    paymentDate,
                    amount,
                    BigDecimal::add);
        }

        Map<String, Object> collectionReport =
                new LinkedHashMap<>();

        collectionReport.put("paymentCount", payments.size());
        collectionReport.put("totalCollected", totalCollected);
        collectionReport.put("collectionsByMethod", collectionsByMethod);
        collectionReport.put("collectionsByDate", collectionsByDate);

        // -------------------------------------------------
        // FINAL RESPONSE
        // -------------------------------------------------

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("startDate", startDate);
        response.put("endDate", endDate);
        response.put("attendanceReport", attendanceReport);
        response.put("billingReport", billingReport);
        response.put("collectionReport", collectionReport);
        response.put("generatedAt", LocalDateTime.now());

        return response;
    }
}
