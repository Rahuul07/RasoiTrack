
package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.CustomerMembership;
import com.rasoikatta.rasoitrack.entity.CustomerMembership.MembershipStatus;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CustomerMembershipRepository
        extends JpaRepository<CustomerMembership, Long> {

    List<CustomerMembership> findAllByCustomer_UserIdOrderByJoiningDateDesc(
            Long customerId
    );

    Optional<CustomerMembership>
    findFirstByCustomer_UserIdAndMembershipStatusOrderByJoiningDateDesc(
            Long customerId,
            MembershipStatus membershipStatus
    );

    Optional<CustomerMembership>
    findFirstByCustomer_UserIdOrderByJoiningDateDesc(Long customerId);
}
