package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.MealPrice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface MealPriceRepository extends JpaRepository<MealPrice, Long> {

    Optional<MealPrice>
    findFirstByMealTypeAndEffectiveFromLessThanEqualAndEffectiveUntilIsNullOrderByEffectiveFromDesc(
            MealPrice.MealType mealType,
            LocalDate date
    );

    List<MealPrice> findAllByOrderByEffectiveFromDesc();

    List<MealPrice> findAllByMealTypeOrderByEffectiveFromDesc(
            MealPrice.MealType mealType
    );

    boolean existsByMealTypeAndEffectiveFrom(
            MealPrice.MealType mealType,
            LocalDate effectiveFrom
    );

    // Find the meal price applicable on a particular date.
    @Query("""
        SELECT price
        FROM MealPrice price
        WHERE price.mealType = :mealType
        AND price.effectiveFrom <= :date
        AND (price.effectiveUntil IS NULL OR price.effectiveUntil >= :date)
        ORDER BY price.effectiveFrom DESC
        """)
    List<MealPrice> findApplicablePrices(
            @Param("mealType") MealPrice.MealType mealType,
            @Param("date") LocalDate date
    );
}