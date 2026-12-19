
package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.CustomerMembership;
import com.rasoikatta.rasoitrack.entity.CustomerMembership.MembershipStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface CustomerMembershipRepository
        extends JpaRepository<CustomerMembership, Long> {

    // Existing method: retrieves all memberships of a customer.
    List<CustomerMembership> findAllByCustomer_UserIdOrderByJoiningDateDesc(
            Long customerId
    );

    // Existing method: retrieves the latest active membership.
    Optional<CustomerMembership>
    findFirstByCustomer_UserIdAndMembershipStatusOrderByJoiningDateDesc(
            Long customerId,
            MembershipStatus membershipStatus
    );

    // Existing method: retrieves the latest membership.
    Optional<CustomerMembership>
    findFirstByCustomer_UserIdOrderByJoiningDateDesc(Long customerId);

    // New method: finds memberships overlapping a billing period.
    @Query("""
        SELECT membership
        FROM CustomerMembership membership
        WHERE membership.customer.userId = :customerId
        AND membership.joiningDate <= :billingEndDate
        AND (
            membership.leavingDate IS NULL
            OR membership.leavingDate >= :billingStartDate
        )
        ORDER BY membership.joiningDate DESC
        """)
    List<CustomerMembership> findMembershipsOverlappingBillingPeriod(
            @Param("customerId") Long customerId,
            @Param("billingStartDate") LocalDate billingStartDate,
            @Param("billingEndDate") LocalDate billingEndDate
    );
}
