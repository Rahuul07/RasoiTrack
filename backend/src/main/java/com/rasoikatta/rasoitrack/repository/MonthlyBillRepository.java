package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.MonthlyBill;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface MonthlyBillRepository extends JpaRepository<MonthlyBill, Long> {

    // Existing method: find a bill covering the requested date range.
    Optional<MonthlyBill>
    findFirstByCustomer_UserIdAndBillTypeAndBillingStartDateLessThanEqualAndBillingEndDateGreaterThanEqualAndBillStatusNot(
            Long customerId,
            MonthlyBill.BillType billType,
            LocalDate startDate,
            LocalDate endDate,
            MonthlyBill.BillStatus billStatus
    );

    // Get a customer's bills, newest billing period first.
    List<MonthlyBill> findAllByCustomer_UserIdOrderByBillingStartDateDesc(
            Long customerId
    );

    // Prevent creating the same bill period twice.
    boolean existsByCustomer_UserIdAndBillTypeAndBillingStartDateAndBillingEndDate(
            Long customerId,
            MonthlyBill.BillType billType,
            LocalDate billingStartDate,
            LocalDate billingEndDate
    );
}