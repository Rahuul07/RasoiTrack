
package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.dto.CreateMembershipRequest;
import com.rasoikatta.rasoitrack.dto.EndMembershipRequest;
import com.rasoikatta.rasoitrack.entity.CustomerDiscontinuation;
import com.rasoikatta.rasoitrack.entity.CustomerMembership;
import com.rasoikatta.rasoitrack.entity.CustomerMembership.MembershipStatus;
import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.event.EmailRequestedEvent;
import com.rasoikatta.rasoitrack.repository.CustomerDiscontinuationRepository;
import com.rasoikatta.rasoitrack.repository.CustomerMembershipRepository;
import com.rasoikatta.rasoitrack.repository.UserRepository;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class OwnerCustomerService {

    private final UserRepository userRepository;
    private final CustomerMembershipRepository membershipRepository;
    private final CustomerDiscontinuationRepository discontinuationRepository;
    private final ApplicationEventPublisher eventPublisher;

    public OwnerCustomerService(
            UserRepository userRepository,
            CustomerMembershipRepository membershipRepository,
            CustomerDiscontinuationRepository discontinuationRepository,
            ApplicationEventPublisher eventPublisher) {

        this.userRepository = userRepository;
        this.membershipRepository = membershipRepository;
        this.discontinuationRepository = discontinuationRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getAllCustomers(String search) {

        List<User> customers =
                userRepository.findAllByRole(User.Role.CUSTOMER);

        String keyword = search == null
                ? ""
                : search.trim().toLowerCase(Locale.ROOT);

        List<Map<String, Object>> result = new ArrayList<>();

        for (User customer : customers) {

            boolean matches = keyword.isEmpty()
                    || contains(customer.getFullName(), keyword)
                    || contains(customer.getEmail(), keyword)
                    || contains(customer.getPhone(), keyword);

            if (!matches) {
                continue;
            }

            Map<String, Object> customerData = new LinkedHashMap<>();

            customerData.put("customerId", customer.getUserId());
            customerData.put("fullName", customer.getFullName());
            customerData.put("email", customer.getEmail());
            customerData.put("phone", customer.getPhone());
            customerData.put("accountStatus",
                    customer.getAccountStatus().name());

            CustomerMembership membership =
                    membershipRepository
                            .findFirstByCustomer_UserIdAndMembershipStatusOrderByJoiningDateDesc(
                                    customer.getUserId(),
                                    MembershipStatus.ACTIVE
                            )
                            .orElseGet(() ->
                                    membershipRepository
                                            .findFirstByCustomer_UserIdOrderByJoiningDateDesc(
                                                    customer.getUserId()
                                            )
                                            .orElse(null)
                            );

            if (membership != null) {
                customerData.put("membershipId",
                        membership.getMembershipId());
                customerData.put("joiningDate",
                        membership.getJoiningDate());
                customerData.put("leavingDate",
                        membership.getLeavingDate());
                customerData.put("membershipStatus",
                        membership.getMembershipStatus().name());
            } else {
                customerData.put("membershipId", null);
                customerData.put("joiningDate", null);
                customerData.put("leavingDate", null);
                customerData.put("membershipStatus", null);
            }

            result.add(customerData);
        }

        return result;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getCustomerProfile(Long customerId) {

        User customer = userRepository
                .findByUserIdAndRole(customerId, User.Role.CUSTOMER)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Customer not found."
                ));

        Map<String, Object> profile = new LinkedHashMap<>();

        profile.put("customerId", customer.getUserId());
        profile.put("fullName", customer.getFullName());
        profile.put("email", customer.getEmail());
        profile.put("phone", customer.getPhone());
        profile.put("accountStatus",
                customer.getAccountStatus().name());

        List<CustomerMembership> memberships =
                membershipRepository
                        .findAllByCustomer_UserIdOrderByJoiningDateDesc(
                                customerId
                        );

        List<Map<String, Object>> membershipHistory =
                new ArrayList<>();

        for (CustomerMembership membership : memberships) {

            Map<String, Object> membershipData =
                    new LinkedHashMap<>();

            membershipData.put("membershipId",
                    membership.getMembershipId());
            membershipData.put("joiningDate",
                    membership.getJoiningDate());
            membershipData.put("leavingDate",
                    membership.getLeavingDate());
            membershipData.put("membershipStatus",
                    membership.getMembershipStatus().name());
            membershipData.put("remarks",
                    membership.getRemarks());

            membershipHistory.add(membershipData);
        }

        profile.put("membershipHistory", membershipHistory);

        return profile;
    }

    @Transactional
    public Map<String, Object> createMembership(
            Long customerId,
            CreateMembershipRequest request) {

        User customer = userRepository
                .findByUserIdAndRole(customerId, User.Role.CUSTOMER)
                .orElseThrow(() ->
                        new IllegalArgumentException("Customer not found."));

        if (customer.getAccountStatus() != User.AccountStatus.ACTIVE) {
            throw new IllegalArgumentException(
                    "Cannot create membership for an inactive customer."
            );
        }

        boolean alreadyHasActiveMembership =
                membershipRepository
                        .findFirstByCustomer_UserIdAndMembershipStatusOrderByJoiningDateDesc(
                                customerId,
                                MembershipStatus.ACTIVE
                        )
                        .isPresent();

        if (alreadyHasActiveMembership) {
            throw new IllegalArgumentException(
                    "Customer already has an active membership."
            );
        }

        CustomerMembership membership = new CustomerMembership();

        membership.setCustomer(customer);
        membership.setJoiningDate(request.getJoiningDate());
        membership.setMembershipStatus(MembershipStatus.ACTIVE);

        String remarks = request.getRemarks();
        membership.setRemarks(
                remarks == null || remarks.isBlank()
                        ? null
                        : remarks.trim()
        );

        CustomerMembership savedMembership =
                membershipRepository.save(membership);

        // Email confirmation to the customer.
        eventPublisher.publishEvent(new EmailRequestedEvent(
                customer.getEmail(),
                customer.getFullName(),
                "Your Rasoi Katta membership is active",
                "Hello " + customer.getFullName() + ",\n\n"
                        + "Your Rasoi Katta mess membership has been activated successfully.\n\n"
                        + "Membership ID: " + savedMembership.getMembershipId() + "\n"
                        + "Joining date: " + savedMembership.getJoiningDate() + "\n\n"
                        + "Please contact the Owner if you have any questions.\n\n"
                        + "Regards,\nRasoi Katta"
        ));

        // Inform all active Owners about the new membership.
        List<User> owners = userRepository.findAllByRole(User.Role.OWNER);

        for (User owner : owners) {
            if (owner.getAccountStatus() == User.AccountStatus.ACTIVE) {
                eventPublisher.publishEvent(new EmailRequestedEvent(
                        owner.getEmail(),
                        owner.getFullName(),
                        "Customer membership activated - RasoiTrack",
                        "Hello " + owner.getFullName() + ",\n\n"
                                + "A customer membership has been activated.\n\n"
                                + "Customer: " + customer.getFullName() + "\n"
                                + "Customer email: " + customer.getEmail() + "\n"
                                + "Membership ID: " + savedMembership.getMembershipId() + "\n"
                                + "Joining date: " + savedMembership.getJoiningDate() + "\n\n"
                                + "Regards,\nRasoi Katta"
                ));
            }
        }

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("message", "Customer membership created successfully.");
        response.put("customerId", customer.getUserId());
        response.put("membershipId", savedMembership.getMembershipId());
        response.put("joiningDate", savedMembership.getJoiningDate());
        response.put("membershipStatus",
                savedMembership.getMembershipStatus().name());
        response.put("remarks", savedMembership.getRemarks());

        return response;
    }

    @Transactional
    public Map<String, Object> endMembership(
            Long customerId,
            Long membershipId,
            EndMembershipRequest request,
            String ownerEmail) {

        User customer = userRepository
                .findByUserIdAndRole(customerId, User.Role.CUSTOMER)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Customer not found."
                ));

        CustomerMembership membership =
                membershipRepository.findById(membershipId)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND, "Membership not found."
                        ));

        if (!membership.getCustomer().getUserId().equals(customerId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Membership does not belong to this customer."
            );
        }

        if (membership.getMembershipStatus() != MembershipStatus.ACTIVE) {
            throw new IllegalArgumentException(
                    "This membership has already ended."
            );
        }

        if (discontinuationRepository
                .existsByMembership_MembershipId(membershipId)) {
            throw new IllegalArgumentException(
                    "A discontinuation record already exists for this membership."
            );
        }

        if (request.getEffectiveLastDate()
                .isBefore(membership.getJoiningDate())) {
            throw new IllegalArgumentException(
                    "Effective last date cannot be before the joining date."
            );
        }

        User owner = userRepository.findByEmail(ownerEmail)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Owner account not found."
                ));

        if (owner.getRole() != User.Role.OWNER
                || owner.getAccountStatus() != User.AccountStatus.ACTIVE) {
            throw new IllegalArgumentException(
                    "Only an active Owner can end a customer membership."
            );
        }

        membership.setLeavingDate(request.getEffectiveLastDate());
        membership.setMembershipStatus(MembershipStatus.ENDED);
        membershipRepository.save(membership);

        CustomerDiscontinuation discontinuation =
                new CustomerDiscontinuation();

        discontinuation.setMembership(membership);
        discontinuation.setCustomer(customer);
        discontinuation.setRecordedBy(owner);
        discontinuation.setEffectiveLastDate(
                request.getEffectiveLastDate()
        );

        discontinuation.setReason(cleanText(request.getReason()));
        discontinuation.setRemarks(cleanText(request.getRemarks()));

        CustomerDiscontinuation saved =
                discontinuationRepository.save(discontinuation);

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("message", "Customer membership ended successfully.");
        response.put("discontinuationId", saved.getDiscontinuationId());
        response.put("customerId", customer.getUserId());
        response.put("membershipId", membership.getMembershipId());
        response.put("effectiveLastDate", saved.getEffectiveLastDate());
        response.put("membershipStatus",
                membership.getMembershipStatus().name());
        response.put("recordedBy", owner.getFullName());
        response.put("reason", saved.getReason());
        response.put("remarks", saved.getRemarks());

        return response;
    }

    private String cleanText(String value) {
        return value == null || value.isBlank()
                ? null
                : value.trim();
    }

    private boolean contains(String value, String keyword) {
        return value != null
                && value.toLowerCase(Locale.ROOT).contains(keyword);
    }
}
