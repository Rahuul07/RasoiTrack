package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.MessFeeHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface MessFeeHistoryRepository
        extends JpaRepository<MessFeeHistory, Long> {

    Optional<MessFeeHistory>
    findFirstByEffectiveFromLessThanEqualAndEffectiveUntilIsNullOrderByEffectiveFromDesc(
            LocalDate date
    );

    List<MessFeeHistory> findAllByOrderByEffectiveFromDesc();

    Optional<MessFeeHistory>
    findFirstByEffectiveFromLessThanEqualAndEffectiveUntilGreaterThanEqual(
            LocalDate date,
            LocalDate sameDate
    );

    boolean existsByEffectiveFrom(LocalDate effectiveFrom);

    // Find the fee applicable on any date, including an open-ended period.
    @Query("""
        SELECT fee
        FROM MessFeeHistory fee
        WHERE fee.effectiveFrom <= :date
        AND (fee.effectiveUntil IS NULL OR fee.effectiveUntil >= :date)
        ORDER BY fee.effectiveFrom DESC
        """)
    List<MessFeeHistory> findApplicableFees(
            @Param("date") LocalDate date
    );
}