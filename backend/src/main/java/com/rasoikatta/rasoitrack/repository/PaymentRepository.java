
package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    @Query("""
    SELECT allocation.payment
    FROM PaymentAllocation allocation
    WHERE allocation.bill.billId = :billId
    ORDER BY allocation.payment.paymentDate DESC
    """)
    List<Payment> findAllByMonthlyBill_BillIdOrderByPaymentDateDesc(
            @Param("billId") Long billId);

    @Query("""
        SELECT COALESCE(SUM(allocation.allocatedAmount), 0)
        FROM PaymentAllocation allocation
        WHERE allocation.bill.billId = :billId
        """)
    BigDecimal calculateTotalPaymentsForBill(
            @Param("billId") Long billId
    );

    List<Payment> findAllByCustomer_UserIdOrderByPaymentDateDesc(
            Long customerId
    );

    List<Payment> findAllByPaymentDateBetweenOrderByPaymentDateAsc(
            LocalDateTime startDate,
            LocalDateTime endDate
    );
}
