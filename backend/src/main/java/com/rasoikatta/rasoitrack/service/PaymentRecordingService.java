
package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.dto.RecordPaymentRequest;
import com.rasoikatta.rasoitrack.entity.BillVersion;
import com.rasoikatta.rasoitrack.entity.MonthlyBill;
import com.rasoikatta.rasoitrack.entity.Payment;
import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.repository.BillVersionRepository;
import com.rasoikatta.rasoitrack.repository.MonthlyBillRepository;
import com.rasoikatta.rasoitrack.repository.PaymentRepository;
import com.rasoikatta.rasoitrack.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

@Service
public class PaymentRecordingService {

    private final UserRepository userRepository;
    private final MonthlyBillRepository monthlyBillRepository;
    private final BillVersionRepository billVersionRepository;
    private final PaymentRepository paymentRepository;

    public PaymentRecordingService(
            UserRepository userRepository,
            MonthlyBillRepository monthlyBillRepository,
            BillVersionRepository billVersionRepository,
            PaymentRepository paymentRepository) {

        this.userRepository = userRepository;
        this.monthlyBillRepository = monthlyBillRepository;
        this.billVersionRepository = billVersionRepository;
        this.paymentRepository = paymentRepository;
    }

    @Transactional
    public Map<String, Object> recordPayment(
            Long billId,
            String ownerEmail,
            RecordPaymentRequest request) {

        User owner = userRepository.findByEmail(ownerEmail)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Owner account not found."));

        if (!"OWNER".equals(owner.getRole().name())
                || !"ACTIVE".equals(owner.getAccountStatus().name())) {
            throw new IllegalArgumentException(
                    "Only an active Owner can record payments.");
        }

        MonthlyBill bill = monthlyBillRepository.findById(billId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Bill not found."));

        if (bill.getBillStatus() != MonthlyBill.BillStatus.CONFIRMED) {
            throw new IllegalArgumentException(
                    "Payments can only be recorded for confirmed bills.");
        }

        BillVersion version = billVersionRepository
                .findFirstByMonthlyBill_BillIdAndVersionStatus(
                        billId, BillVersion.VersionStatus.CONFIRMED)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Confirmed bill version not found."));

        BigDecimal grandTotal = version.getGrandTotal();

        if (grandTotal == null || grandTotal.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(
                    "Invalid bill total.");
        }

        BigDecimal amountPaid = request.getAmountPaid();

        if (amountPaid == null || amountPaid.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Payment amount must be greater than zero.");
        }

        String method = request.getPaymentMethod()
                .trim()
                .toUpperCase(Locale.ROOT);

        Payment.PaymentMethod paymentMethod;

        try {
            paymentMethod = Payment.PaymentMethod.valueOf(method);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(
                    "Invalid payment method. Use CASH, UPI, BANK_TRANSFER or OTHER.");
        }

        BigDecimal previousPayments =
                paymentRepository.calculateTotalPaymentsForBill(billId);

        if (previousPayments == null) {
            previousPayments = BigDecimal.ZERO;
        }

        BigDecimal amountLeft = grandTotal.subtract(previousPayments);

        if (amountLeft.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "This bill has already been fully paid.");
        }

        if (amountPaid.compareTo(amountLeft) > 0) {
            throw new IllegalArgumentException(
                    "Payment cannot exceed the amount left to pay: "
                            + amountLeft);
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

        paymentRepository.save(payment);

        BigDecimal totalPayments = previousPayments.add(amountPaid);
        BigDecimal remainingAmount = grandTotal.subtract(totalPayments);

        if (remainingAmount.compareTo(BigDecimal.ZERO) == 0) {
            bill.setPaymentStatus(MonthlyBill.PaymentStatus.PAID);
        } else {
            bill.setPaymentStatus(MonthlyBill.PaymentStatus.PARTIAL);
        }

        monthlyBillRepository.save(bill);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("message", "Payment recorded successfully.");
        response.put("paymentId", payment.getPaymentId());
        response.put("billId", billId);
        response.put("customerId", bill.getCustomer().getUserId());
        response.put("amountPaid", amountPaid);
        response.put("paymentMethod", paymentMethod.name());
        response.put("transactionReference",
                payment.getTransactionReference());
        response.put("paymentDate", payment.getPaymentDate());
        response.put("totalPaymentsReceived", totalPayments);
        response.put("amountLeftToPay", remainingAmount);
        response.put("paymentStatus", bill.getPaymentStatus().name());

        return response;
    }
}
