
package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.MonthlyBill;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface MonthlyBillRepository extends JpaRepository<MonthlyBill, Long> {

    Optional<MonthlyBill>
    findFirstByCustomer_UserIdAndBillTypeAndBillingStartDateLessThanEqualAndBillingEndDateGreaterThanEqualAndBillStatusNot(
            Long customerId,
            MonthlyBill.BillType billType,
            LocalDate startDate,
            LocalDate endDate,
            MonthlyBill.BillStatus billStatus
    );

    List<MonthlyBill> findAllByCustomer_UserIdOrderByBillingStartDateDesc(
            Long customerId
    );

    boolean existsByCustomer_UserIdAndBillTypeAndBillingStartDateAndBillingEndDate(
            Long customerId,
            MonthlyBill.BillType billType,
            LocalDate billingStartDate,
            LocalDate billingEndDate
    );

    List<MonthlyBill>
    findAllByBillTypeAndBillStatusAndPaymentStatusInAndDueDate(
            MonthlyBill.BillType billType,
            MonthlyBill.BillStatus billStatus,
            List<MonthlyBill.PaymentStatus> paymentStatuses,
            LocalDate dueDate
    );
}
