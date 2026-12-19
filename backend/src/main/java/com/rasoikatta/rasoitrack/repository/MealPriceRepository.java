
package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.MealPrice;
import org.springframework.data.jpa.repository.JpaRepository;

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
}
