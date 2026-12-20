
package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.dto.RecordPaymentRequest;
import com.rasoikatta.rasoitrack.entity.BillVersion;
import com.rasoikatta.rasoitrack.entity.MonthlyBill;
import com.rasoikatta.rasoitrack.entity.Notification;
import com.rasoikatta.rasoitrack.entity.Payment;
import com.rasoikatta.rasoitrack.entity.PaymentAllocation;
import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.repository.BillVersionRepository;
import com.rasoikatta.rasoitrack.repository.MonthlyBillRepository;
import com.rasoikatta.rasoitrack.repository.PaymentAllocationRepository;
import com.rasoikatta.rasoitrack.repository.PaymentRepository;
import com.rasoikatta.rasoitrack.repository.UserRepository;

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
    private final NotificationService notificationService;

    public PaymentRecordingService(
            UserRepository userRepository,
            MonthlyBillRepository monthlyBillRepository,
            BillVersionRepository billVersionRepository,
            PaymentRepository paymentRepository,
            PaymentAllocationService paymentAllocationService,
            PaymentAllocationRepository paymentAllocationRepository,
            BillPaymentStatusService billPaymentStatusService,
            NotificationService notificationService) {

        this.userRepository = userRepository;
        this.monthlyBillRepository = monthlyBillRepository;
        this.billVersionRepository = billVersionRepository;
        this.paymentRepository = paymentRepository;
        this.paymentAllocationService = paymentAllocationService;
        this.paymentAllocationRepository = paymentAllocationRepository;
        this.billPaymentStatusService = billPaymentStatusService;
        this.notificationService = notificationService;
    }

    @Transactional
    public Map<String, Object> recordPayment(
            Long billId,
            String ownerEmail,
            RecordPaymentRequest request) {

        // 1. Validate Owner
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

        // 2. Validate the bill used to record this payment
        MonthlyBill bill = monthlyBillRepository.findById(billId)
                .orElseThrow(() ->
                        new RuntimeException("Bill not found."));

        if (!"CONFIRMED".equals(bill.getBillStatus().name())) {
            throw new RuntimeException(
                    "Payment can only be recorded against a confirmed bill.");
        }

        BillVersion confirmedVersion =
                billVersionRepository
                        .findFirstByMonthlyBill_BillIdAndVersionStatusOrderByVersionNumberDesc(
                                billId,
                                BillVersion.VersionStatus.CONFIRMED)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Confirmed bill version not found."));

        // 3. Validate payment amount
        BigDecimal amountPaid = request.getAmountPaid();

        if (amountPaid == null ||
                amountPaid.compareTo(BigDecimal.ZERO) <= 0) {
            throw new RuntimeException(
                    "Payment amount must be greater than zero.");
        }

        // 4. Validate payment method
        Payment.PaymentMethod paymentMethod;

        try {
            paymentMethod = Payment.PaymentMethod.valueOf(
                    request.getPaymentMethod().trim().toUpperCase());
        } catch (IllegalArgumentException exception) {
            throw new RuntimeException(
                    "Invalid payment method. Use CASH, UPI, BANK_TRANSFER or OTHER.");
        }

        // 5. Create the payment record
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

        // 6. Allocate the payment automatically or manually
        paymentAllocationService.allocatePayment(payment, request);

        // 7. Refresh the status of every bill receiving an allocation
        List<PaymentAllocation> allocations =
                paymentAllocationRepository
                        .findAllByPayment_PaymentId(payment.getPaymentId());

        for (PaymentAllocation allocation : allocations) {
            billPaymentStatusService.refreshPaymentStatus(
                    allocation.getBill().getBillId());
        }

        // 8. Automatically notify the customer about the payment.
        notificationService.createNotification(
                bill.getCustomer().getUserId(),
                "Payment received",
                "Your payment of ₹" + amountPaid
                        + " via " + paymentMethod.name()
                        + " has been recorded successfully for Bill #"
                        + billId + ".",
                Notification.NotificationType.PAYMENT,
                "PAYMENT",
                payment.getPaymentId()
        );

        // 9. Calculate the anchor bill's current payment summary
        BigDecimal totalPaymentsReceived =
                paymentRepository.calculateTotalPaymentsForBill(billId);

        BigDecimal amountLeftToPay =
                confirmedVersion.getGrandTotal()
                        .subtract(totalPaymentsReceived);

        if (amountLeftToPay.compareTo(BigDecimal.ZERO) < 0) {
            amountLeftToPay = BigDecimal.ZERO;
        }

        // 10. Prepare allocation details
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

        // 11. Prepare response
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
