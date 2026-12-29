
package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.MonthlyBill;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT bill
            FROM MonthlyBill bill
            WHERE bill.customer.userId = :customerId
            ORDER BY bill.billId ASC
            """)
    List<MonthlyBill> findAllByCustomerIdForUpdate(
            @Param("customerId") Long customerId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT bill
            FROM MonthlyBill bill
            WHERE bill.billId = :billId
            """)
    Optional<MonthlyBill> findByIdForUpdate(
            @Param("billId") Long billId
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
