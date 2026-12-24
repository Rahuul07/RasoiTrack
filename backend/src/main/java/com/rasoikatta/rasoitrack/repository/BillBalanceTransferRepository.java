
package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.BillBalanceTransfer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface BillBalanceTransferRepository
        extends JpaRepository<BillBalanceTransfer, Long> {

    Optional<BillBalanceTransfer> findBySourceBill_BillId(
            Long sourceBillId
    );

    boolean existsBySourceBill_BillId(
            Long sourceBillId
    );

    List<BillBalanceTransfer>
    findAllByDestinationBill_BillIdOrderByTransferIdAsc(
            Long destinationBillId
    );

    @Query("""
        SELECT COALESCE(SUM(transfer.transferredAmount), 0)
        FROM BillBalanceTransfer transfer
        WHERE transfer.sourceBill.billId = :sourceBillId
        """)
    BigDecimal calculateTransferredAmountForSourceBill(
            @Param("sourceBillId") Long sourceBillId
    );
}
