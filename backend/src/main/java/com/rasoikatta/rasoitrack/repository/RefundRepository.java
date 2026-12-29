
package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.Refund;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface RefundRepository extends JpaRepository<Refund, Long> {

    List<Refund> findAllByCustomer_UserIdOrderByCreatedAtDesc(Long customerId);

    List<Refund> findAllByBill_BillIdOrderByCreatedAtDesc(Long billId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT refund
            FROM Refund refund
            WHERE refund.refundId = :refundId
            """)
    Optional<Refund> findByIdForUpdate(
            @Param("refundId") Long refundId
    );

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
