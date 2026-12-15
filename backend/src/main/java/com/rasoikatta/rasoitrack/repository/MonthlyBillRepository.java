
package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.MonthlyBill;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;

public interface MonthlyBillRepository
        extends JpaRepository<MonthlyBill, Long> {

    Optional<MonthlyBill>
    findFirstByCustomer_UserIdAndBillTypeAndBillingStartDateLessThanEqualAndBillingEndDateGreaterThanEqualAndBillStatusNot(
            Long customerId,
            MonthlyBill.BillType billType,
            LocalDate startDate,
            LocalDate endDate,
            MonthlyBill.BillStatus billStatus
    );
}
