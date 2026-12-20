
package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.PaymentAllocation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface PaymentAllocationRepository
        extends JpaRepository<PaymentAllocation, Long> {

    List<PaymentAllocation> findAllByBill_BillIdOrderByCreatedAtAsc(
            Long billId
    );

    List<PaymentAllocation> findAllByPayment_PaymentId(
            Long paymentId
    );

    @Query("""
        SELECT COALESCE(SUM(allocation.allocatedAmount), 0)
        FROM PaymentAllocation allocation
        WHERE allocation.bill.billId = :billId
        """)
    BigDecimal calculateTotalAllocatedForBill(
            @Param("billId") Long billId
    );

    @Query("""
        SELECT COALESCE(SUM(allocation.allocatedAmount), 0)
        FROM PaymentAllocation allocation
        WHERE allocation.payment.paymentId = :paymentId
        """)
    BigDecimal calculateTotalAllocatedForPayment(
            @Param("paymentId") Long paymentId
    );
}
