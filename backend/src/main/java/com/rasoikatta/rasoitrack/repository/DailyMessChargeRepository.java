
package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.DailyMessCharge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface DailyMessChargeRepository
        extends JpaRepository<DailyMessCharge, Long> {

    List<DailyMessCharge> findAllByBill_BillIdOrderByChargeDateAsc(
            Long billId
    );

    List<DailyMessCharge> findAllByCustomerIdAndChargeDateBetweenOrderByChargeDateAsc(
            Long customerId,
            LocalDate startDate,
            LocalDate endDate
    );

    boolean existsByBill_BillIdAndChargeDate(
            Long billId,
            LocalDate chargeDate
    );

    @Query("""
        SELECT COALESCE(SUM(charge.dailyAmount), 0)
        FROM DailyMessCharge charge
        WHERE charge.bill.billId = :billId
        """)
    BigDecimal calculateTotalDailyCharges(
            @Param("billId") Long billId
    );
}
