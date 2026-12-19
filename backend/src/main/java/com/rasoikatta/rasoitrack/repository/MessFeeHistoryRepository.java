
package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.MessFeeHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface MessFeeHistoryRepository
        extends JpaRepository<MessFeeHistory, Long> {

    Optional<MessFeeHistory>
    findFirstByEffectiveFromLessThanEqualAndEffectiveUntilIsNullOrderByEffectiveFromDesc(
            LocalDate date
    );

    List<MessFeeHistory>
    findAllByOrderByEffectiveFromDesc();

    Optional<MessFeeHistory>
    findFirstByEffectiveFromLessThanEqualAndEffectiveUntilGreaterThanEqual(
            LocalDate date1,
            LocalDate date2
    );

    boolean existsByEffectiveFrom(LocalDate effectiveFrom);
}
