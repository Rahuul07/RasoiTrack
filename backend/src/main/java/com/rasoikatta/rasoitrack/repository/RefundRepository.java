
package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.Refund;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface RefundRepository extends JpaRepository<Refund, Long> {

    List<Refund> findAllByCustomer_UserIdOrderByCreatedAtDesc(Long customerId);

    List<Refund> findAllByBill_BillIdOrderByCreatedAtDesc(Long billId);

    @Query("""
        SELECT COALESCE(SUM(refund.refundAmount), 0)
        FROM Refund refund
        WHERE refund.bill.billId = :billId
        AND refund.refundStatus IN :statuses
        """)
    BigDecimal calculateReservedRefundAmount(
            @Param("billId") Long billId,
            @Param("statuses") List<Refund.RefundStatus> statuses
    );
}
