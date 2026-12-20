package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.ExtraItemPrice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ExtraItemPriceRepository
        extends JpaRepository<ExtraItemPrice, Long> {

    List<ExtraItemPrice> findAllByItem_ItemIdOrderByEffectiveFromDesc(
            Long itemId
    );

    Optional<ExtraItemPrice>
    findFirstByItem_ItemIdAndEffectiveFromLessThanEqualAndEffectiveUntilIsNullOrderByEffectiveFromDesc(
            Long itemId,
            LocalDate date
    );

    Optional<ExtraItemPrice>
    findFirstByItem_ItemIdAndEffectiveFromLessThanEqualAndEffectiveUntilGreaterThanEqualOrderByEffectiveFromDesc(
            Long itemId,
            LocalDate date,
            LocalDate sameDate
    );

    boolean existsByItem_ItemIdAndEffectiveFrom(
            Long itemId,
            LocalDate effectiveFrom
    );

    Optional<ExtraItemPrice>
    findFirstByItem_ItemIdOrderByEffectiveFromDesc(Long itemId);

    @Query("""
        SELECT price
        FROM ExtraItemPrice price
        WHERE price.item.itemId = :itemId
        AND price.effectiveFrom <= :date
        AND (
            price.effectiveUntil IS NULL
            OR price.effectiveUntil >= :date
        )
        ORDER BY price.effectiveFrom DESC
        """)
    List<ExtraItemPrice> findApplicablePrices(
            @Param("itemId") Long itemId,
            @Param("date") LocalDate date
    );
}