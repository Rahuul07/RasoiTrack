
package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.dto.SetMealPriceRequest;
import com.rasoikatta.rasoitrack.dto.SetMessFeeRequest;
import com.rasoikatta.rasoitrack.entity.MealPrice;
import com.rasoikatta.rasoitrack.entity.MessFeeHistory;
import com.rasoikatta.rasoitrack.repository.MealPriceRepository;
import com.rasoikatta.rasoitrack.repository.MessFeeHistoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

@Service
public class MessPricingService {

    private final MessFeeHistoryRepository messFeeHistoryRepository;
    private final MealPriceRepository mealPriceRepository;

    public MessPricingService(
            MessFeeHistoryRepository messFeeHistoryRepository,
            MealPriceRepository mealPriceRepository) {
        this.messFeeHistoryRepository = messFeeHistoryRepository;
        this.mealPriceRepository = mealPriceRepository;
    }

    @Transactional
    public MessFeeHistory setMessFee(SetMessFeeRequest request) {

        validatePrice(request.getMonthlyFee(), "Monthly fee");

        if (request.getEffectiveFrom() == null) {
            throw new IllegalArgumentException("Effective date is required.");
        }

        List<MessFeeHistory> history =
                messFeeHistoryRepository.findAllByOrderByEffectiveFromDesc();

        if (!history.isEmpty()) {
            MessFeeHistory latest = history.get(0);

            if (!request.getEffectiveFrom().isAfter(latest.getEffectiveFrom())) {
                throw new IllegalArgumentException(
                        "The new effective date must be after the latest mess fee date."
                );
            }

            if (latest.getEffectiveUntil() == null) {
                latest.setEffectiveUntil(request.getEffectiveFrom().minusDays(1));
                messFeeHistoryRepository.save(latest);
            }
        }

        MessFeeHistory fee = new MessFeeHistory();
        fee.setMonthlyFee(request.getMonthlyFee());
        fee.setEffectiveFrom(request.getEffectiveFrom());
        fee.setEffectiveUntil(null);
        fee.setRemarks(validateRemarks(request.getRemarks()));

        return messFeeHistoryRepository.save(fee);
    }

    @Transactional
    public MealPrice setMealPrice(SetMealPriceRequest request) {

        validatePrice(request.getPrice(), "Meal price");

        if (request.getEffectiveFrom() == null) {
            throw new IllegalArgumentException("Effective date is required.");
        }

        if (request.getMealType() == null || request.getMealType().isBlank()) {
            throw new IllegalArgumentException("Meal type is required.");
        }

        String mealType = request.getMealType().trim().toUpperCase(Locale.ROOT);

        if (!List.of("BREAKFAST", "LUNCH", "DINNER").contains(mealType)) {
            throw new IllegalArgumentException(
                    "Meal type must be BREAKFAST, LUNCH, or DINNER."
            );
        }

       MealPrice.MealType mealTypeEnum = MealPrice.MealType.valueOf(mealType);

List<MealPrice> history =
        mealPriceRepository.findAllByMealTypeOrderByEffectiveFromDesc(mealTypeEnum);

        if (!history.isEmpty()) {
            MealPrice latest = history.get(0);

            if (!request.getEffectiveFrom().isAfter(latest.getEffectiveFrom())) {
                throw new IllegalArgumentException(
                        "The new effective date must be after the latest price date for "
                                + mealType + "."
                );
            }

            if (latest.getEffectiveUntil() == null) {
                latest.setEffectiveUntil(request.getEffectiveFrom().minusDays(1));
                mealPriceRepository.save(latest);
            }
        }

        MealPrice mealPrice = new MealPrice();
        mealPrice.setMealType(MealPrice.MealType.valueOf(mealType));
        mealPrice.setPrice(request.getPrice());
        mealPrice.setEffectiveFrom(request.getEffectiveFrom());
        mealPrice.setEffectiveUntil(null);
        mealPrice.setRemarks(validateRemarks(request.getRemarks()));

        return mealPriceRepository.save(mealPrice);
    }

    @Transactional(readOnly = true)
    public List<MessFeeHistory> getMessFeeHistory() {
        return messFeeHistoryRepository.findAllByOrderByEffectiveFromDesc();
    }

    @Transactional(readOnly = true)
    public List<MealPrice> getMealPriceHistory() {
        return mealPriceRepository.findAllByOrderByEffectiveFromDesc();
    }

    @Transactional(readOnly = true)
    public List<MealPrice> getMealPriceHistory(String mealType) {

        if (mealType == null || mealType.isBlank()) {
            throw new IllegalArgumentException("Meal type is required.");
        }

        String normalizedType = mealType.trim().toUpperCase(Locale.ROOT);

        if (!List.of("BREAKFAST", "LUNCH", "DINNER").contains(normalizedType)) {
            throw new IllegalArgumentException(
                    "Meal type must be BREAKFAST, LUNCH, or DINNER."
            );
        }
return mealPriceRepository
        .findAllByMealTypeOrderByEffectiveFromDesc(
                MealPrice.MealType.valueOf(normalizedType)
        );
    }

    private void validatePrice(BigDecimal price, String fieldName) {

        if (price == null || price.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    fieldName + " must be greater than zero."
            );
        }
    }

    private String validateRemarks(String remarks) {

        if (remarks != null && remarks.length() > 255) {
            throw new IllegalArgumentException(
                    "Remarks cannot exceed 255 characters."
            );
        }

        return remarks == null || remarks.isBlank() ? null : remarks.trim();
    }
}
