
package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.dto.RecordPaymentRequest;
import com.rasoikatta.rasoitrack.entity.BillVersion;
import com.rasoikatta.rasoitrack.entity.MonthlyBill;
import com.rasoikatta.rasoitrack.entity.Notification;
import com.rasoikatta.rasoitrack.entity.Payment;
import com.rasoikatta.rasoitrack.entity.PaymentAllocation;
import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.event.EmailRequestedEvent;
import com.rasoikatta.rasoitrack.repository.BillBalanceTransferRepository;
import com.rasoikatta.rasoitrack.repository.BillVersionRepository;
import com.rasoikatta.rasoitrack.repository.MonthlyBillRepository;
import com.rasoikatta.rasoitrack.repository.PaymentAllocationRepository;
import com.rasoikatta.rasoitrack.repository.PaymentRepository;
import com.rasoikatta.rasoitrack.repository.UserRepository;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class PaymentRecordingService {

    private final UserRepository userRepository;
    private final MonthlyBillRepository monthlyBillRepository;
    private final BillVersionRepository billVersionRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentAllocationService paymentAllocationService;
    private final PaymentAllocationRepository paymentAllocationRepository;
    private final BillPaymentStatusService billPaymentStatusService;
    private final BillBalanceTransferRepository balanceTransferRepository;
    private final NotificationService notificationService;
    private final ApplicationEventPublisher eventPublisher;

    public PaymentRecordingService(
            UserRepository userRepository,
            MonthlyBillRepository monthlyBillRepository,
            BillVersionRepository billVersionRepository,
            PaymentRepository paymentRepository,
            PaymentAllocationService paymentAllocationService,
            PaymentAllocationRepository paymentAllocationRepository,
            BillPaymentStatusService billPaymentStatusService,
            BillBalanceTransferRepository balanceTransferRepository,
            NotificationService notificationService,
            ApplicationEventPublisher eventPublisher) {

        this.userRepository = userRepository;
        this.monthlyBillRepository = monthlyBillRepository;
        this.billVersionRepository = billVersionRepository;
        this.paymentRepository = paymentRepository;
        this.paymentAllocationService = paymentAllocationService;
        this.paymentAllocationRepository = paymentAllocationRepository;
        this.billPaymentStatusService = billPaymentStatusService;
        this.balanceTransferRepository = balanceTransferRepository;
        this.notificationService = notificationService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public Map<String, Object> recordPayment(
            Long billId,
            String ownerEmail,
            RecordPaymentRequest request) {

        User owner = userRepository.findByEmail(ownerEmail)
                .orElseThrow(() ->
                        new RuntimeException("Owner account not found."));

        if (!"OWNER".equals(owner.getRole().name())) {
            throw new RuntimeException(
                    "Only an Owner can record payments.");
        }

        if (!"ACTIVE".equals(owner.getAccountStatus().name())) {
            throw new RuntimeException(
                    "Your Owner account is inactive.");
        }

        MonthlyBill bill = monthlyBillRepository.findById(billId)
                .orElseThrow(() ->
                        new RuntimeException("Bill not found."));

        if (!"CONFIRMED".equals(bill.getBillStatus().name())) {
            throw new RuntimeException(
                    "Payment can only be recorded against a confirmed bill.");
        }

        if (balanceTransferRepository.existsBySourceBill_BillId(billId)) {
            throw new RuntimeException(
                    "This bill's remaining balance has already been transferred "
                            + "to another bill. Please record the payment against "
                            + "the newer bill instead.");
        }

        BillVersion confirmedVersion =
                billVersionRepository
                        .findFirstByMonthlyBill_BillIdAndVersionStatusOrderByVersionNumberDesc(
                                billId,
                                BillVersion.VersionStatus.CONFIRMED)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Confirmed bill version not found."));

        BigDecimal amountPaid = request.getAmountPaid();

        if (amountPaid == null
                || amountPaid.compareTo(BigDecimal.ZERO) <= 0) {
            throw new RuntimeException(
                    "Payment amount must be greater than zero.");
        }

        Payment.PaymentMethod paymentMethod;

        try {
            paymentMethod = Payment.PaymentMethod.valueOf(
                    request.getPaymentMethod().trim().toUpperCase());
        } catch (IllegalArgumentException | NullPointerException exception) {
            throw new RuntimeException(
                    "Invalid payment method. Use CASH, UPI, BANK_TRANSFER or OTHER.");
        }

        Payment payment = new Payment();

        payment.setCustomer(bill.getCustomer());
        payment.setMonthlyBill(bill);
        payment.setAmountPaid(amountPaid);
        payment.setPaymentMethod(paymentMethod);
        payment.setTransactionReference(
                request.getTransactionReference());
        payment.setPaymentDate(LocalDateTime.now());
        payment.setReceivedBy(owner);

        payment = paymentRepository.save(payment);

        paymentAllocationService.allocatePayment(payment, request);

        List<PaymentAllocation> allocations =
                paymentAllocationRepository
                        .findAllByPayment_PaymentId(payment.getPaymentId());

        for (PaymentAllocation allocation : allocations) {
            billPaymentStatusService.refreshPaymentStatus(
                    allocation.getBill().getBillId());
        }

        notificationService.createNotification(
                bill.getCustomer().getUserId(),
                "Payment received",
                "Your payment of ₹" + amountPaid
                        + " via " + paymentMethod.name()
                        + " has been recorded successfully.",
                Notification.NotificationType.PAYMENT,
                "PAYMENT",
                payment.getPaymentId()
        );

        BigDecimal totalPaymentsReceived =
                paymentRepository.calculateTotalPaymentsForBill(billId);

        if (totalPaymentsReceived == null) {
            totalPaymentsReceived = BigDecimal.ZERO;
        }

        BigDecimal amountLeftToPay =
                confirmedVersion.getGrandTotal()
                        .subtract(totalPaymentsReceived)
                        .max(BigDecimal.ZERO);

        eventPublisher.publishEvent(
                new EmailRequestedEvent(
                        bill.getCustomer().getEmail(),
                        bill.getCustomer().getFullName(),
                        "Payment received - RasoiTrack",
                        "Hello " + bill.getCustomer().getFullName() + ",\n\n"
                                + "Your payment has been recorded successfully.\n\n"
                                + "Bill number: #" + billId + "\n"
                                + "Payment amount: ₹" + amountPaid + "\n"
                                + "Payment method: " + paymentMethod.name() + "\n"
                                + "Payment reference: "
                                + (payment.getTransactionReference() == null
                                        ? "Not provided"
                                        : payment.getTransactionReference())
                                + "\n"
                                + "Total payments received for this bill: ₹"
                                + totalPaymentsReceived + "\n"
                                + "Amount left to pay: ₹"
                                + amountLeftToPay + "\n\n"
                                + "Thank you,\nRasoi Katta Team"
                )
        );

        List<Map<String, Object>> allocationDetails = new ArrayList<>();

        for (PaymentAllocation allocation : allocations) {
            Map<String, Object> allocationData =
                    new LinkedHashMap<>();

            allocationData.put(
                    "billId",
                    allocation.getBill().getBillId());

            allocationData.put(
                    "allocatedAmount",
                    allocation.getAllocatedAmount());

            allocationDetails.add(allocationData);
        }

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("message", "Payment recorded successfully.");
        response.put("paymentId", payment.getPaymentId());
        response.put("billId", billId);
        response.put("customerId", bill.getCustomer().getUserId());
        response.put("amountPaid", amountPaid);
        response.put("paymentMethod", paymentMethod);
        response.put(
                "transactionReference",
                payment.getTransactionReference());
        response.put("paymentDate", payment.getPaymentDate());
        response.put("allocationMode",
                request.getAllocationMode() == null
                        ? "AUTO"
                        : request.getAllocationMode().toUpperCase());
        response.put("allocations", allocationDetails);
        response.put(
                "totalPaymentsReceived",
                totalPaymentsReceived);
        response.put("amountLeftToPay", amountLeftToPay);
        response.put(
                "paymentStatus",
                bill.getPaymentStatus().name());

        return response;
    }
}
