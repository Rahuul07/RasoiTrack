
package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.CustomerAbsenceRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface CustomerAbsenceRequestRepository
        extends JpaRepository<CustomerAbsenceRequest, Long> {

    List<CustomerAbsenceRequest>
    findAllByCustomer_UserIdOrderByStartDateDesc(Long customerId);

    List<CustomerAbsenceRequest>
    findAllByRequestStatusOrderByCreatedAtAsc(
            CustomerAbsenceRequest.RequestStatus requestStatus
    );

    List<CustomerAbsenceRequest>
    findAllByCustomer_UserIdAndRequestStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
            Long customerId,
            CustomerAbsenceRequest.RequestStatus requestStatus,
            LocalDate endDate,
            LocalDate startDate
    );
}
