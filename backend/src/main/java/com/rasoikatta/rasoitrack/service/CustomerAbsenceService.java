package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.dto.AbsenceRequestResponse;
import com.rasoikatta.rasoitrack.dto.CreateAbsenceRequest;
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

import java.time.LocalDate;
import java.util.List;

@Service
public class CustomerAbsenceService {

    private final CustomerAbsenceRequestRepository absenceRequestRepository;
    private final UserRepository userRepository;
    private final CustomerMembershipRepository membershipRepository;
    private final NotificationService notificationService;
    private final ApplicationEventPublisher eventPublisher;

    public CustomerAbsenceService(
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

    @Transactional
    public AbsenceRequestResponse createRequest(
            CreateAbsenceRequest request,
            String customerEmail) {

        User customer = userRepository.findByEmail(customerEmail)
                .orElseThrow(() ->
                        new IllegalArgumentException("Customer account not found"));

        if (customer.getRole() != User.Role.CUSTOMER) {
            throw new IllegalArgumentException("Only customers can submit absence requests");
        }

        if (customer.getAccountStatus() != User.AccountStatus.ACTIVE) {
            throw new IllegalArgumentException("Customer account is inactive");
        }

        LocalDate startDate = request.getStartDate();
        LocalDate endDate = request.getEndDate();

        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("Start date and end date are required");
        }

        if (!startDate.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException(
                    "Absence request must be submitted at least one day in advance");
        }

        if (!endDate.equals(startDate.plusDays(2))) {
            throw new IllegalArgumentException(
                    "Absence request must cover exactly three consecutive days");
        }

        // Verify that one membership covers the complete absence period.
        boolean membershipCoversPeriod = membershipRepository
                .findAllByCustomer_UserIdOrderByJoiningDateDesc(customer.getUserId())
                .stream()
                .anyMatch(membership ->
                        !membership.getJoiningDate().isAfter(startDate)
                                && (membership.getLeavingDate() == null
                                || !membership.getLeavingDate().isBefore(endDate))
                );

        if (!membershipCoversPeriod) {
            throw new IllegalArgumentException(
                    "You can submit an absence request only for dates covered by your mess membership.");
        }

        CustomerAbsenceRequest absenceRequest =
                new CustomerAbsenceRequest();

        absenceRequest.setCustomer(customer);
        absenceRequest.setStartDate(startDate);
        absenceRequest.setEndDate(endDate);
        absenceRequest.setRequestStatus(
                CustomerAbsenceRequest.RequestStatus.PENDING);
        absenceRequest.setDeductionStatus(
                CustomerAbsenceRequest.DeductionStatus.PENDING);
        absenceRequest.setDeductionAmount(
                java.math.BigDecimal.ZERO);

        CustomerAbsenceRequest savedRequest =
                absenceRequestRepository.save(absenceRequest);

        String title = "New absence request";
        String message = customer.getFullName()
                + " submitted an absence request from "
                + startDate + " to " + endDate + ".";

        List<User> owners = userRepository.findAllByRole(User.Role.OWNER);

        for (User owner : owners) {
            if (owner.getAccountStatus() == User.AccountStatus.ACTIVE) {
                notificationService.createNotification(
                        owner.getUserId(),
                        title,
                        message,
                        Notification.NotificationType.ABSENCE,
                        "ABSENCE_REQUEST",
                        savedRequest.getRequestId()
                );

                // Email active Owners after the request is committed.
                eventPublisher.publishEvent(
                        new EmailRequestedEvent(
                                owner.getEmail(),
                                owner.getFullName(),
                                "New customer absence request - RasoiTrack",
                                "Hello " + owner.getFullName() + ",\n\n"
                                        + customer.getFullName()
                                        + " submitted a new absence request.\n\n"
                                        + "Request ID: #" + savedRequest.getRequestId() + "\n"
                                        + "Customer: " + customer.getFullName() + "\n"
                                        + "Absence start date: " + startDate + "\n"
                                        + "Absence end date: " + endDate + "\n\n"
                                        + "Please log in to RasoiTrack to review this request.\n\n"
                                        + "RasoiTrack - Rasoi Katta"
                        )
                );
            }
        }

        return new AbsenceRequestResponse(savedRequest);
    }

    @Transactional(readOnly = true)
    public List<AbsenceRequestResponse> getMyRequests(String customerEmail) {

        User customer = userRepository.findByEmail(customerEmail)
                .orElseThrow(() ->
                        new IllegalArgumentException("Customer account not found"));

        if (customer.getRole() != User.Role.CUSTOMER) {
            throw new IllegalArgumentException("Only customers can view these requests");
        }

        if (customer.getAccountStatus() != User.AccountStatus.ACTIVE) {
            throw new IllegalArgumentException("Customer account is inactive");
        }

        return absenceRequestRepository
                .findAllByCustomer_UserIdOrderByStartDateDesc(customer.getUserId())
                .stream()
                .map(AbsenceRequestResponse::new)
                .toList();
    }
}