
package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.dto.SetMealPriceRequest;
import com.rasoikatta.rasoitrack.dto.SetMessFeeRequest;
import com.rasoikatta.rasoitrack.entity.MealPrice;
import com.rasoikatta.rasoitrack.entity.MessFeeHistory;
import com.rasoikatta.rasoitrack.repository.MealPriceRepository;
import com.rasoikatta.rasoitrack.repository.MessFeeHistoryRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MessPricingServiceTests {

    @Mock
    private MessFeeHistoryRepository messFeeHistoryRepository;

    @Mock
    private MealPriceRepository mealPriceRepository;

    private MessPricingService service;

    @BeforeEach
    void setUp() {
        service = new MessPricingService(
                messFeeHistoryRepository,
                mealPriceRepository
        );
    }

    private SetMessFeeRequest feeRequest(
            BigDecimal amount,
            LocalDate effectiveDate,
            String remarks
    ) {
        SetMessFeeRequest request = new SetMessFeeRequest();
        request.setMonthlyFee(amount);
        request.setEffectiveFrom(effectiveDate);
        request.setRemarks(remarks);
        return request;
    }

    private SetMealPriceRequest mealRequest(
            String mealType,
            BigDecimal amount,
            LocalDate effectiveDate,
            String remarks
    ) {
        SetMealPriceRequest request = new SetMealPriceRequest();
        request.setMealType(mealType);
        request.setPrice(amount);
        request.setEffectiveFrom(effectiveDate);
        request.setRemarks(remarks);
        return request;
    }

    @Test
    void shouldCreateFirstMessFee() {

        when(messFeeHistoryRepository.findAllByOrderByEffectiveFromDesc())
                .thenReturn(List.of());

        when(messFeeHistoryRepository.save(any(MessFeeHistory.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        MessFeeHistory result = service.setMessFee(
                feeRequest(
                        new BigDecimal("3000.00"),
                        LocalDate.of(2026, 12, 1),
                        "Initial fee"
                )
        );

        assertEquals(new BigDecimal("3000.00"), result.getMonthlyFee());
        assertEquals(LocalDate.of(2026, 12, 1), result.getEffectiveFrom());
        assertNull(result.getEffectiveUntil());
        assertEquals("Initial fee", result.getRemarks());

        verify(messFeeHistoryRepository).save(any(MessFeeHistory.class));
    }

    @Test
    void shouldClosePreviousMessFeeWhenNewFeeIsAdded() {

        MessFeeHistory previous = new MessFeeHistory();
        previous.setMonthlyFee(new BigDecimal("2800.00"));
        previous.setEffectiveFrom(LocalDate.of(2026, 11, 1));

        when(messFeeHistoryRepository.findAllByOrderByEffectiveFromDesc())
                .thenReturn(List.of(previous));

        when(messFeeHistoryRepository.save(any(MessFeeHistory.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        MessFeeHistory result = service.setMessFee(
                feeRequest(
                        new BigDecimal("3000.00"),
                        LocalDate.of(2026, 12, 1),
                        null
                )
        );

        assertEquals(LocalDate.of(2026, 11, 30), previous.getEffectiveUntil());
        assertEquals(new BigDecimal("3000.00"), result.getMonthlyFee());
        assertEquals(LocalDate.of(2026, 12, 1), result.getEffectiveFrom());

        verify(messFeeHistoryRepository, times(2))
                .save(any(MessFeeHistory.class));
    }

    @Test
    void shouldRejectZeroMessFee() {

        SetMessFeeRequest request = feeRequest(
                BigDecimal.ZERO,
                LocalDate.of(2026, 12, 1),
                null
        );

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.setMessFee(request)
        );

        assertEquals("Monthly fee must be greater than zero.", exception.getMessage());

        verifyNoInteractions(messFeeHistoryRepository);
    }

    @Test
    void shouldRejectMessFeeEffectiveDateNotAfterLatestDate() {

        MessFeeHistory previous = new MessFeeHistory();
        previous.setMonthlyFee(new BigDecimal("2800.00"));
        previous.setEffectiveFrom(LocalDate.of(2026, 12, 1));

        when(messFeeHistoryRepository.findAllByOrderByEffectiveFromDesc())
                .thenReturn(List.of(previous));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.setMessFee(
                        feeRequest(
                                new BigDecimal("3000.00"),
                                LocalDate.of(2026, 12, 1),
                                null
                        )
                )
        );

        assertEquals(
                "The new effective date must be after the latest mess fee date.",
                exception.getMessage()
        );

        verify(messFeeHistoryRepository, never()).save(any());
    }

    @Test
    void shouldCreateMealPriceWithNormalizedMealType() {

        when(mealPriceRepository
                .findAllByMealTypeOrderByEffectiveFromDesc(
                        MealPrice.MealType.BREAKFAST
                ))
                .thenReturn(List.of());

        when(mealPriceRepository.save(any(MealPrice.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        MealPrice result = service.setMealPrice(
                mealRequest(
                        " breakfast ",
                        new BigDecimal("30.00"),
                        LocalDate.of(2026, 12, 19),
                        "Breakfast price"
                )
        );

        assertEquals(MealPrice.MealType.BREAKFAST, result.getMealType());
        assertEquals(new BigDecimal("30.00"), result.getPrice());
        assertEquals(LocalDate.of(2026, 12, 19), result.getEffectiveFrom());
        assertNull(result.getEffectiveUntil());
        assertEquals("Breakfast price", result.getRemarks());
    }

    @Test
    void shouldClosePreviousMealPriceWhenNewPriceIsAdded() {

        MealPrice previous = new MealPrice();
        previous.setMealType(MealPrice.MealType.LUNCH);
        previous.setPrice(new BigDecimal("60.00"));
        previous.setEffectiveFrom(LocalDate.of(2026, 11, 1));

        when(mealPriceRepository
                .findAllByMealTypeOrderByEffectiveFromDesc(
                        MealPrice.MealType.LUNCH
                ))
                .thenReturn(List.of(previous));

        when(mealPriceRepository.save(any(MealPrice.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        MealPrice result = service.setMealPrice(
                mealRequest(
                        "LUNCH",
                        new BigDecimal("70.00"),
                        LocalDate.of(2026, 12, 1),
                        null
                )
        );

        assertEquals(LocalDate.of(2026, 11, 30), previous.getEffectiveUntil());
        assertEquals(new BigDecimal("70.00"), result.getPrice());
        assertEquals(MealPrice.MealType.LUNCH, result.getMealType());

        verify(mealPriceRepository, times(2)).save(any(MealPrice.class));
    }

    @Test
    void shouldRejectInvalidMealType() {

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.setMealPrice(
                        mealRequest(
                                "SNACKS",
                                new BigDecimal("20.00"),
                                LocalDate.of(2026, 12, 1),
                                null
                        )
                )
        );

        assertEquals(
                "Meal type must be BREAKFAST, LUNCH, or DINNER.",
                exception.getMessage()
        );

        verifyNoInteractions(mealPriceRepository);
    }

    @Test
    void shouldRejectMealPriceWithMissingEffectiveDate() {

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.setMealPrice(
                        mealRequest(
                                "DINNER",
                                new BigDecimal("70.00"),
                                null,
                                null
                        )
                )
        );

        assertEquals("Effective date is required.", exception.getMessage());

        verifyNoInteractions(mealPriceRepository);
    }

    @Test
    void shouldReturnMealPriceHistoryForSelectedMealType() {

        MealPrice breakfast = new MealPrice();
        breakfast.setMealType(MealPrice.MealType.BREAKFAST);
        breakfast.setPrice(new BigDecimal("30.00"));

        when(mealPriceRepository
                .findAllByMealTypeOrderByEffectiveFromDesc(
                        MealPrice.MealType.BREAKFAST
                ))
                .thenReturn(List.of(breakfast));

        List<MealPrice> result = service.getMealPriceHistory(" breakfast ");

        assertEquals(1, result.size());
        assertEquals(MealPrice.MealType.BREAKFAST, result.get(0).getMealType());
    }
}
