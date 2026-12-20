
package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.entity.BillVersion;
import com.rasoikatta.rasoitrack.entity.MonthlyBill;
import com.rasoikatta.rasoitrack.entity.Notification;
import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.repository.BillVersionRepository;
import com.rasoikatta.rasoitrack.repository.MonthlyBillRepository;
import com.rasoikatta.rasoitrack.repository.PaymentRepository;
import com.rasoikatta.rasoitrack.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class BillConfirmationService {

    private final MonthlyBillRepository monthlyBillRepository;
    private final BillVersionRepository billVersionRepository;
    private final UserRepository userRepository;
    private final PaymentRepository paymentRepository;
    private final NotificationService notificationService;

    public BillConfirmationService(
            MonthlyBillRepository monthlyBillRepository,
            BillVersionRepository billVersionRepository,
            UserRepository userRepository,
            PaymentRepository paymentRepository,
            NotificationService notificationService) {

        this.monthlyBillRepository = monthlyBillRepository;
        this.billVersionRepository = billVersionRepository;
        this.userRepository = userRepository;
        this.paymentRepository = paymentRepository;
        this.notificationService = notificationService;
    }

    @Transactional
    public Map<String, Object> confirmBill(
            Long billId,
            String ownerEmail) {

        User owner = userRepository.findByEmail(ownerEmail)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Owner account not found."));

        if (owner.getRole() != User.Role.OWNER
                || owner.getAccountStatus() != User.AccountStatus.ACTIVE) {
            throw new IllegalArgumentException(
                    "Only an active Owner can confirm bills.");
        }

        MonthlyBill bill = monthlyBillRepository.findById(billId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Bill not found."));

        if (bill.getBillStatus() == MonthlyBill.BillStatus.VOID) {
            throw new IllegalArgumentException(
                    "A void bill cannot be confirmed.");
        }

        BillVersion draftVersion = billVersionRepository
                .findFirstByMonthlyBill_BillIdAndVersionStatus(
                        billId, BillVersion.VersionStatus.DRAFT)
                .orElseThrow(() -> new IllegalArgumentException(
                        "No DRAFT bill version is available for confirmation."));

        // Supersede the previous confirmed version, if one exists.
        BillVersion previousConfirmedVersion = billVersionRepository
                .findFirstByMonthlyBill_BillIdAndVersionStatusOrderByVersionNumberDesc(
                        billId, BillVersion.VersionStatus.CONFIRMED)
                .orElse(null);

        if (previousConfirmedVersion != null) {
            previousConfirmedVersion.setVersionStatus(
                    BillVersion.VersionStatus.SUPERSEDED);

            billVersionRepository.save(previousConfirmedVersion);
        }

        // Confirm the new draft version.
        draftVersion.setVersionStatus(
                BillVersion.VersionStatus.CONFIRMED);

        draftVersion.setConfirmedBy(owner);

        billVersionRepository.save(draftVersion);

        bill.setBillStatus(MonthlyBill.BillStatus.CONFIRMED);

        // Recalculate payment status using all payments already received.
        BigDecimal totalPayments =
                paymentRepository.calculateTotalPaymentsForBill(billId);

        if (totalPayments == null) {
            totalPayments = BigDecimal.ZERO;
        }

        BigDecimal grandTotal = draftVersion.getGrandTotal();

        if (grandTotal == null) {
            throw new IllegalArgumentException(
                    "Confirmed bill version has no grand total.");
        }

        BigDecimal amountLeft = grandTotal.subtract(totalPayments);

        if (totalPayments.compareTo(BigDecimal.ZERO) <= 0) {
            bill.setPaymentStatus(MonthlyBill.PaymentStatus.PENDING);
        } else if (amountLeft.compareTo(BigDecimal.ZERO) <= 0) {
            bill.setPaymentStatus(MonthlyBill.PaymentStatus.PAID);
            amountLeft = BigDecimal.ZERO;
        } else {
            bill.setPaymentStatus(MonthlyBill.PaymentStatus.PARTIAL);
        }

        monthlyBillRepository.save(bill);

        // Automatically notify the customer after bill confirmation.
        notificationService.createNotification(
                bill.getCustomer().getUserId(),
                "Your bill is confirmed",
                "Bill #" + bill.getBillId()
                        + " has been confirmed. Grand total: ₹"
                        + grandTotal
                        + ". Payment due date: "
                        + bill.getDueDate() + ".",
                Notification.NotificationType.BILL,
                "MONTHLY_BILL",
                bill.getBillId()
        );

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("message", "Bill version confirmed successfully.");
        response.put("billId", bill.getBillId());
        response.put("versionId", draftVersion.getVersionId());
        response.put("versionNumber", draftVersion.getVersionNumber());
        response.put("versionStatus", draftVersion.getVersionStatus().name());
        response.put("billStatus", bill.getBillStatus().name());
        response.put("totalBeforeDeductions",
                draftVersion.getTotalBeforeDeductions());
        response.put("totalDeductions",
                draftVersion.getTotalDeductions());
        response.put("grandTotal", grandTotal);
        response.put("totalPaymentsReceived", totalPayments);
        response.put("amountLeftToPay", amountLeft);
        response.put("paymentStatus", bill.getPaymentStatus().name());
        response.put("confirmedBy", owner.getFullName());

        return response;
    }
}
