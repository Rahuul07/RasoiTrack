
package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.entity.BillBalanceTransfer;
import com.rasoikatta.rasoitrack.entity.BillItem;
import com.rasoikatta.rasoitrack.entity.BillVersion;
import com.rasoikatta.rasoitrack.entity.MonthlyBill;
import com.rasoikatta.rasoitrack.entity.Notification;
import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.event.EmailRequestedEvent;
import com.rasoikatta.rasoitrack.repository.BillBalanceTransferRepository;
import com.rasoikatta.rasoitrack.repository.BillItemRepository;
import com.rasoikatta.rasoitrack.repository.BillVersionRepository;
import com.rasoikatta.rasoitrack.repository.MonthlyBillRepository;
import com.rasoikatta.rasoitrack.repository.PaymentAllocationRepository;
import com.rasoikatta.rasoitrack.repository.PaymentRepository;
import com.rasoikatta.rasoitrack.repository.UserRepository;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class BillConfirmationService {

    private final MonthlyBillRepository monthlyBillRepository;
    private final BillVersionRepository billVersionRepository;
    private final BillItemRepository billItemRepository;
    private final UserRepository userRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentAllocationRepository paymentAllocationRepository;
    private final BillBalanceTransferRepository balanceTransferRepository;
    private final NotificationService notificationService;
    private final ApplicationEventPublisher eventPublisher;

    public BillConfirmationService(
            MonthlyBillRepository monthlyBillRepository,
            BillVersionRepository billVersionRepository,
            BillItemRepository billItemRepository,
            UserRepository userRepository,
            PaymentRepository paymentRepository,
            PaymentAllocationRepository paymentAllocationRepository,
            BillBalanceTransferRepository balanceTransferRepository,
            NotificationService notificationService,
            ApplicationEventPublisher eventPublisher) {

        this.monthlyBillRepository = monthlyBillRepository;
        this.billVersionRepository = billVersionRepository;
        this.billItemRepository = billItemRepository;
        this.userRepository = userRepository;
        this.paymentRepository = paymentRepository;
        this.paymentAllocationRepository = paymentAllocationRepository;
        this.balanceTransferRepository = balanceTransferRepository;
        this.notificationService = notificationService;
        this.eventPublisher = eventPublisher;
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

        // Recheck every carried balance immediately before confirmation.
        List<BillItem> items =
                billItemRepository
                        .findAllByBillVersion_VersionIdOrderByBillItemIdAsc(
                                draftVersion.getVersionId());

        for (BillItem item : items) {

            if (item.getItemType() != BillItem.ItemType.PREVIOUS_BALANCE
                    || !"PREVIOUS_BILL".equals(item.getSourceType())) {
                continue;
            }

            Long sourceBillId = item.getSourceId();

            if (sourceBillId == null) {
                throw new IllegalArgumentException(
                        "A previous balance item has no source bill.");
            }

            MonthlyBill sourceBill = monthlyBillRepository.findById(sourceBillId)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Source bill not found: " + sourceBillId));

            if (!sourceBill.getCustomer().getUserId()
                    .equals(bill.getCustomer().getUserId())) {
                throw new IllegalArgumentException(
                        "A previous balance cannot be transferred between customers.");
            }

            if (sourceBill.getBillStatus()
                    != MonthlyBill.BillStatus.CONFIRMED
                    || sourceBill.getBillingEndDate() == null
                    || !sourceBill.getBillingEndDate()
                            .isBefore(bill.getBillingStartDate())) {
                throw new IllegalArgumentException(
                        "The source bill is not eligible for previous balance transfer.");
            }

            if (balanceTransferRepository.existsBySourceBill_BillId(
                    sourceBillId)) {
                throw new IllegalArgumentException(
                        "The previous balance from Bill #"
                                + sourceBillId + " has already been transferred.");
            }

            BillVersion sourceVersion = billVersionRepository
                    .findFirstByMonthlyBill_BillIdAndVersionStatusOrderByVersionNumberDesc(
                            sourceBillId,
                            BillVersion.VersionStatus.CONFIRMED)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Confirmed version not found for source Bill #"
                                    + sourceBillId));

            BigDecimal allocated =
                    paymentAllocationRepository
                            .calculateTotalAllocatedForBill(sourceBillId);

            if (allocated == null) {
                allocated = BigDecimal.ZERO;
            }

            BigDecimal transferred =
                    balanceTransferRepository
                            .calculateTransferredAmountForSourceBill(sourceBillId);

            if (transferred == null) {
                transferred = BigDecimal.ZERO;
            }

            BigDecimal currentBalance =
                    sourceVersion.getGrandTotal()
                            .subtract(allocated)
                            .subtract(transferred)
                            .max(BigDecimal.ZERO);

            if (currentBalance.signum() <= 0) {
                item.setTotalAmount(BigDecimal.ZERO);
                item.setUnitPrice(BigDecimal.ZERO);
            } else {
                item.setTotalAmount(currentBalance);
                item.setUnitPrice(currentBalance);
            }
        }

        // Recalculate totals after refreshing carried balances.
        BigDecimal totalBeforeDeductions = BigDecimal.ZERO;
        BigDecimal totalDeductions = BigDecimal.ZERO;
        BigDecimal grandTotal = BigDecimal.ZERO;

        for (BillItem item : items) {

            BigDecimal amount = item.getTotalAmount();

            if (amount == null) {
                amount = BigDecimal.ZERO;
            }

            grandTotal = grandTotal.add(amount);

            if (amount.signum() >= 0) {
                totalBeforeDeductions =
                        totalBeforeDeductions.add(amount);
            } else {
                totalDeductions =
                        totalDeductions.add(amount.abs());
            }
        }

        billItemRepository.saveAll(items);

        draftVersion.setTotalBeforeDeductions(totalBeforeDeductions);
        draftVersion.setTotalDeductions(totalDeductions);
        draftVersion.setGrandTotal(grandTotal);

        // Save the refreshed version before creating transfer records.
        billVersionRepository.save(draftVersion);

        BillVersion previousConfirmedVersion = billVersionRepository
                .findFirstByMonthlyBill_BillIdAndVersionStatusOrderByVersionNumberDesc(
                        billId, BillVersion.VersionStatus.CONFIRMED)
                .orElse(null);

        if (previousConfirmedVersion != null) {
            previousConfirmedVersion.setVersionStatus(
                    BillVersion.VersionStatus.SUPERSEDED);
            billVersionRepository.save(previousConfirmedVersion);
        }

        draftVersion.setVersionStatus(BillVersion.VersionStatus.CONFIRMED);
        draftVersion.setConfirmedBy(owner);
        billVersionRepository.save(draftVersion);

        // The transfer is recorded only after the destination version is confirmed.
        for (BillItem item : items) {

            if (item.getItemType() != BillItem.ItemType.PREVIOUS_BALANCE
                    || !"PREVIOUS_BILL".equals(item.getSourceType())
                    || item.getTotalAmount() == null
                    || item.getTotalAmount().signum() <= 0) {
                continue;
            }

            MonthlyBill sourceBill = monthlyBillRepository.findById(
                    item.getSourceId()
            ).orElseThrow(() -> new IllegalArgumentException(
                    "Source bill not found: " + item.getSourceId()));

            if (balanceTransferRepository.existsBySourceBill_BillId(
                    sourceBill.getBillId())) {
                throw new IllegalArgumentException(
                        "The previous balance from Bill #"
                                + sourceBill.getBillId()
                                + " has already been transferred.");
            }

            BillBalanceTransfer transfer = new BillBalanceTransfer();
            transfer.setSourceBill(sourceBill);
            transfer.setDestinationBill(bill);
            transfer.setTransferredAmount(item.getTotalAmount());

            balanceTransferRepository.save(transfer);

            // The transferred balance is no longer separately payable
            // against the source bill.
            sourceBill.setPaymentStatus(
                    MonthlyBill.PaymentStatus.PAID);
            monthlyBillRepository.save(sourceBill);
        }

        bill.setBillStatus(MonthlyBill.BillStatus.CONFIRMED);

        BigDecimal totalPayments =
                paymentRepository.calculateTotalPaymentsForBill(billId);

        if (totalPayments == null) {
            totalPayments = BigDecimal.ZERO;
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

        boolean isFinalSettlement =
                bill.getBillType() == MonthlyBill.BillType.FINAL_SETTLEMENT;

        String notificationTitle = isFinalSettlement
                ? "Your final settlement is confirmed"
                : "Your bill is confirmed";

        String notificationMessage;

        if (isFinalSettlement) {
            notificationMessage =
                    "Your final settlement #" + bill.getBillId()
                            + " has been confirmed. Grand total: ₹"
                            + grandTotal
                            + ". Amount left to pay: ₹"
                            + amountLeft + ".";
        } else {
            notificationMessage =
                    "Bill #" + bill.getBillId()
                            + " has been confirmed. Grand total: ₹"
                            + grandTotal
                            + ". Payment due date: "
                            + bill.getDueDate() + ".";
        }

        notificationService.createNotification(
                bill.getCustomer().getUserId(),
                notificationTitle,
                notificationMessage,
                Notification.NotificationType.BILL,
                "MONTHLY_BILL",
                bill.getBillId()
        );

        String emailSubject = isFinalSettlement
                ? "Your RasoiTrack final settlement is confirmed"
                : "Your RasoiTrack bill is confirmed";

        String emailContent;

        if (isFinalSettlement) {
            emailContent =
                    "Hello " + bill.getCustomer().getFullName() + ",\n\n"
                            + "Your final settlement has been confirmed.\n\n"
                            + "Settlement number: #" + bill.getBillId() + "\n"
                            + "Settlement period: "
                            + bill.getBillingStartDate()
                            + " to " + bill.getBillingEndDate() + "\n"
                            + "Grand total: ₹" + grandTotal + "\n"
                            + "Total payments received: ₹" + totalPayments + "\n"
                            + "Amount left to pay: ₹" + amountLeft + "\n\n"
                            + "Please contact the Rasoi Katta Owner if you "
                            + "have any questions about your final settlement.\n\n"
                            + "Thank you,\nRasoi Katta Team";
        } else {
            emailContent =
                    "Hello " + bill.getCustomer().getFullName() + ",\n\n"
                            + "Your bill #" + bill.getBillId()
                            + " has been confirmed.\n\n"
                            + "Grand total: ₹" + grandTotal + "\n"
                            + "Total payments received: ₹" + totalPayments + "\n"
                            + "Amount left to pay: ₹" + amountLeft + "\n"
                            + "Payment due date: " + bill.getDueDate() + "\n\n"
                            + "Please contact the Rasoi Katta Owner if you "
                            + "have any questions.\n\n"
                            + "Thank you,\nRasoi Katta Team";
        }

        eventPublisher.publishEvent(
                new EmailRequestedEvent(
                        bill.getCustomer().getEmail(),
                        bill.getCustomer().getFullName(),
                        emailSubject,
                        emailContent
                )
        );

        Map<String, Object> response = new LinkedHashMap<>();

        response.put(
                "message",
                isFinalSettlement
                        ? "Final settlement confirmed successfully."
                        : "Bill version confirmed successfully."
        );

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
