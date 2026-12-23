package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.dto.AbsenceRequestResponse;
import com.rasoikatta.rasoitrack.dto.ReviewAbsenceRequest;
import com.rasoikatta.rasoitrack.entity.CustomerAbsenceRequest;
import com.rasoikatta.rasoitrack.entity.Notification;
import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.event.EmailRequestedEvent;
import com.rasoikatta.rasoitrack.repository.CustomerAbsenceRequestRepository;
import com.rasoikatta.rasoitrack.repository.CustomerMembershipRepository;
import com.rasoikatta.rasoitrack.repository.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class OwnerAbsenceService {

    private final CustomerAbsenceRequestRepository absenceRequestRepository;
    private final UserRepository userRepository;
    private final CustomerMembershipRepository membershipRepository;
    private final NotificationService notificationService;
    private final ApplicationEventPublisher eventPublisher;

    public OwnerAbsenceService(
            CustomerAbsenceRequestRepository absenceRequestRepository,
            UserRepository userRepository,
            CustomerMembershipRepository membershipRepository,
            NotificationService notificationService,
            ApplicationEventPublisher eventPublisher) {
        this.absenceRequestRepository = absenceRequestRepository;
        this.userRepository = userRepository;
        this.membershipRepository = membershipRepository;
        this.notificationService = notificationService;
        this.eventPublisher = eventPublisher;
    }

    private User getActiveOwner(String ownerEmail) {

        User owner = userRepository.findByEmail(ownerEmail)
                .orElseThrow(() ->
                        new IllegalArgumentException("Owner account not found"));

        if (owner.getRole() != User.Role.OWNER) {
            throw new IllegalArgumentException("Only Owners can review absence requests");
        }

        if (owner.getAccountStatus() != User.AccountStatus.ACTIVE) {
            throw new IllegalArgumentException("Owner account is inactive");
        }

        return owner;
    }

    @Transactional(readOnly = true)
    public List<AbsenceRequestResponse> getPendingRequests(String ownerEmail) {

        getActiveOwner(ownerEmail);

        return absenceRequestRepository
                .findAllByRequestStatusOrderByCreatedAtAsc(
                        CustomerAbsenceRequest.RequestStatus.PENDING)
                .stream()
                .map(AbsenceRequestResponse::new)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AbsenceRequestResponse> getAllRequests(String ownerEmail) {

        getActiveOwner(ownerEmail);

        return absenceRequestRepository.findAll()
                .stream()
                .map(AbsenceRequestResponse::new)
                .toList();
    }

    @Transactional
    public AbsenceRequestResponse reviewRequest(
            Long requestId,
            ReviewAbsenceRequest request,
            String ownerEmail) {

        User owner = getActiveOwner(ownerEmail);

        CustomerAbsenceRequest absenceRequest =
                absenceRequestRepository.findById(requestId)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Absence request not found"));

        if (absenceRequest.getRequestStatus()
                != CustomerAbsenceRequest.RequestStatus.PENDING) {
            throw new IllegalArgumentException(
                    "This absence request has already been reviewed");
        }

        if (request.getDecision() == null) {
            throw new IllegalArgumentException("Review decision is required");
        }

        // Verify membership before allowing approval.
        if (request.getDecision() == ReviewAbsenceRequest.Decision.APPROVED) {

            Long customerId = absenceRequest.getCustomer().getUserId();

            boolean membershipCoversPeriod = membershipRepository
                    .findAllByCustomer_UserIdOrderByJoiningDateDesc(customerId)
                    .stream()
                    .anyMatch(membership ->
                            !membership.getJoiningDate().isAfter(absenceRequest.getStartDate())
                                    && (membership.getLeavingDate() == null
                                    || !membership.getLeavingDate().isBefore(absenceRequest.getEndDate()))
                    );

            if (!membershipCoversPeriod) {
                throw new IllegalArgumentException(
                        "This absence request cannot be approved because the requested dates are outside the customer's mess membership.");
            }
        }

        absenceRequest.setReviewedBy(owner);
        absenceRequest.setReviewedAt(LocalDateTime.now());

        String title;
        String message;

        if (request.getDecision()
                == ReviewAbsenceRequest.Decision.APPROVED) {

            absenceRequest.setRequestStatus(
                    CustomerAbsenceRequest.RequestStatus.APPROVED);

            absenceRequest.setDeductionStatus(
                    CustomerAbsenceRequest.DeductionStatus.PENDING);

            absenceRequest.setDeductionAmount(
                    java.math.BigDecimal.ZERO);

            absenceRequest.setDeductionReason(
                    "Approved. Attendance verification is pending.");

            title = "Absence request approved";
            message = "Your absence request from "
                    + absenceRequest.getStartDate()
                    + " to " + absenceRequest.getEndDate()
                    + " has been approved. Attendance verification is still pending.";

        } else {

            absenceRequest.setRequestStatus(
                    CustomerAbsenceRequest.RequestStatus.REJECTED);

            absenceRequest.setDeductionStatus(
                    CustomerAbsenceRequest.DeductionStatus.NOT_ELIGIBLE);

            absenceRequest.setDeductionAmount(
                    java.math.BigDecimal.ZERO);

            absenceRequest.setDeductionReason(
                    "Request rejected by Owner.");

            title = "Absence request rejected";
            message = "Your absence request from "
                    + absenceRequest.getStartDate()
                    + " to " + absenceRequest.getEndDate()
                    + " has been rejected.";
        }

        CustomerAbsenceRequest savedRequest =
                absenceRequestRepository.save(absenceRequest);

        notificationService.createNotification(
                savedRequest.getCustomer().getUserId(),
                title,
                message,
                Notification.NotificationType.ABSENCE,
                "ABSENCE_REQUEST",
                savedRequest.getRequestId()
        );

        eventPublisher.publishEvent(new EmailRequestedEvent(
                savedRequest.getCustomer().getEmail(),
                savedRequest.getCustomer().getFullName(),
                title + " - Rasoi Katta",
                "Hello " + savedRequest.getCustomer().getFullName() + ",\n\n"
                        + message + "\n\n"
                        + "Request ID: " + savedRequest.getRequestId() + "\n\n"
                        + "Regards,\nRasoi Katta"
        ));

        return new AbsenceRequestResponse(savedRequest);
    }
}