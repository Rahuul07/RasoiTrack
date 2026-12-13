
package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.CustomerDiscontinuation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CustomerDiscontinuationRepository
        extends JpaRepository<CustomerDiscontinuation, Long> {

    boolean existsByMembership_MembershipId(Long membershipId);

    Optional<CustomerDiscontinuation> findByMembership_MembershipId(
            Long membershipId
    );

    List<CustomerDiscontinuation>
    findAllByMembership_Customer_UserIdOrderByEffectiveLastDateDesc(
            Long customerId
    );
}
