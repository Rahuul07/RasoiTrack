
package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.dto.RecordRefundRequest;
import com.rasoikatta.rasoitrack.dto.RefundResponse;
import com.rasoikatta.rasoitrack.entity.BillVersion;
import com.rasoikatta.rasoitrack.entity.MonthlyBill;
import com.rasoikatta.rasoitrack.entity.Refund;
import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.event.EmailRequestedEvent;
import com.rasoikatta.rasoitrack.repository.BillVersionRepository;
import com.rasoikatta.rasoitrack.repository.MonthlyBillRepository;
import com.rasoikatta.rasoitrack.repository.PaymentAllocationRepository;
import com.rasoikatta.rasoitrack.repository.RefundRepository;
import com.rasoikatta.rasoitrack.repository.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class RefundService {

    private final RefundRepository refundRepository;
    private final MonthlyBillRepository monthlyBillRepository;
    private final BillVersionRepository billVersionRepository;
    private final PaymentAllocationRepository paymentAllocationRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final ApplicationEventPublisher eventPublisher;

    public RefundService(
            RefundRepository refundRepository,
            MonthlyBillRepository monthlyBillRepository,
            BillVersionRepository billVersionRepository,
            PaymentAllocationRepository paymentAllocationRepository,
            UserRepository userRepository,
            NotificationService notificationService,
            ApplicationEventPublisher eventPublisher
    ) {
        this.refundRepository = refundRepository;
        this.monthlyBillRepository = monthlyBillRepository;
        this.billVersionRepository = billVersionRepository;
        this.paymentAllocationRepository = paymentAllocationRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public RefundResponse recordRefund(
            Long billId,
            RecordRefundRequest request,
            String ownerEmail
    ) {
        User owner = requireActiveOwner(ownerEmail);

        // Lock the bill so simultaneous refund requests cannot reserve
        // the same refundable balance.
        MonthlyBill bill = monthlyBillRepository.findByIdForUpdate(billId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Bill not found."));

        if (bill.getBillStatus() != MonthlyBill.BillStatus.CONFIRMED) {
            throw new IllegalArgumentException(
                    "Refunds can only be recorded against a confirmed bill."
            );
        }

        BillVersion confirmedVersion = billVersionRepository
                .findFirstByMonthlyBill_BillIdAndVersionStatusOrderByVersionNumberDesc(
                        billId,
                        BillVersion.VersionStatus.CONFIRMED
                )
                .orElseThrow(() -> new IllegalArgumentException(
                        "Confirmed bill version not found."
                ));

        BigDecimal totalPayments =
                paymentAllocationRepository.calculateTotalAllocatedForBill(billId);

        if (totalPayments == null) {
            totalPayments = BigDecimal.ZERO;
        }

        BigDecimal totalRefundedOrReserved =
                refundRepository.calculateReservedRefundAmount(
                        billId,
                        List.of(
                                Refund.RefundStatus.PENDING,
                                Refund.RefundStatus.COMPLETED
                        )
                );

        if (totalRefundedOrReserved == null) {
            totalRefundedOrReserved = BigDecimal.ZERO;
        }

        BigDecimal refundableAmount = totalPayments
                .subtract(confirmedVersion.getGrandTotal())
                .subtract(totalRefundedOrReserved);

        if (refundableAmount.compareTo(BigDecimal.ZERO) < 0) {
            refundableAmount = BigDecimal.ZERO;
        }

        if (request == null
                || request.getRefundAmount() == null
                || request.getRefundAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Refund amount must be greater than zero.");
        }

        if (request.getRefundAmount().compareTo(refundableAmount) > 0) {
            throw new IllegalArgumentException(
                    "Refund amount exceeds the refundable balance. Available amount: "
                            + refundableAmount
            );
        }

        if (request.getRefundMethod() == null) {
            throw new IllegalArgumentException("Refund method is required.");
        }

        if (request.getReason() == null || request.getReason().isBlank()) {
            throw new IllegalArgumentException("Refund reason is required.");
        }

        Refund refund = new Refund();
        refund.setCustomer(bill.getCustomer());
        refund.setBill(bill);
        refund.setRefundAmount(request.getRefundAmount());
        refund.setRefundMethod(request.getRefundMethod());
        refund.setRefundStatus(Refund.RefundStatus.PENDING);
        refund.setReason(request.getReason().trim());
        refund.setProcessedBy(owner);

        return toResponse(refundRepository.save(refund));
    }

    @Transactional
    public RefundResponse updateRefundStatus(
            Long refundId,
            Refund.RefundStatus newStatus,
            String ownerEmail
    ) {
        User owner = requireActiveOwner(ownerEmail);

        Refund refund = refundRepository.findByIdForUpdate(refundId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Refund not found."));

        if (refund.getRefundStatus() != Refund.RefundStatus.PENDING) {
            throw new IllegalArgumentException(
                    "Only pending refunds can be updated."
            );
        }

        if (newStatus != Refund.RefundStatus.COMPLETED
                && newStatus != Refund.RefundStatus.CANCELLED) {
            throw new IllegalArgumentException(
                    "Refund status must be COMPLETED or CANCELLED."
            );
        }

        refund.setRefundStatus(newStatus);
        refund.setProcessedBy(owner);
        refund.setRefundDate(LocalDateTime.now());

        Refund savedRefund = refundRepository.save(refund);

        String title = newStatus == Refund.RefundStatus.COMPLETED
                ? "Refund completed"
                : "Refund cancelled";

        String message = newStatus == Refund.RefundStatus.COMPLETED
                ? "Your refund of ₹" + refund.getRefundAmount()
                    + " for Bill #" + refund.getBill().getBillId()
                    + " has been completed."
                : "Your refund request of ₹" + refund.getRefundAmount()
                    + " for Bill #" + refund.getBill().getBillId()
                    + " has been cancelled.";

        notificationService.createNotification(
                refund.getCustomer().getUserId(),
                title,
                message,
                com.rasoikatta.rasoitrack.entity.Notification.NotificationType.REFUND,
                "REFUND",
                refund.getRefundId()
        );

        eventPublisher.publishEvent(new EmailRequestedEvent(
                refund.getCustomer().getEmail(),
                refund.getCustomer().getFullName(),
                title + " - Rasoi Katta",
                "Hello " + refund.getCustomer().getFullName() + ",\n\n"
                        + message + "\n\n"
                        + "Refund ID: " + refund.getRefundId() + "\n"
                        + "Refund method: " + refund.getRefundMethod() + "\n\n"
                        + "Regards,\nRasoi Katta"
        ));

        return toResponse(savedRefund);
    }

    private User requireActiveOwner(String ownerEmail) {
        User owner = userRepository.findByEmail(ownerEmail)
                .orElseThrow(() ->
                        new IllegalArgumentException("Owner account not found."));

        if (owner.getRole() != User.Role.OWNER
                || owner.getAccountStatus() != User.AccountStatus.ACTIVE) {
            throw new IllegalArgumentException(
                    "Only an active Owner can manage refunds."
            );
        }

        return owner;
    }

    @Transactional(readOnly = true)
    public List<RefundResponse> getCustomerRefunds(Long customerId) {
        return refundRepository
                .findAllByCustomer_UserIdOrderByCreatedAtDesc(customerId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RefundResponse> getBillRefunds(Long billId) {
        return refundRepository
                .findAllByBill_BillIdOrderByCreatedAtDesc(billId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private RefundResponse toResponse(Refund refund) {
        RefundResponse response = new RefundResponse();

        response.setRefundId(refund.getRefundId());
        response.setCustomerId(refund.getCustomer().getUserId());
        response.setBillId(refund.getBill().getBillId());
        response.setRefundAmount(refund.getRefundAmount());
        response.setRefundMethod(refund.getRefundMethod());
        response.setRefundDate(refund.getRefundDate());
        response.setRefundStatus(refund.getRefundStatus());
        response.setReason(refund.getReason());

        if (refund.getProcessedBy() != null) {
            response.setProcessedBy(refund.getProcessedBy().getUserId());
        }

        response.setCreatedAt(refund.getCreatedAt());

        return response;
    }
}
