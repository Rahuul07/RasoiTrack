
package com.rasoikatta.rasoitrack.controller;

import com.rasoikatta.rasoitrack.dto.SetMealPriceRequest;
import com.rasoikatta.rasoitrack.dto.SetMessFeeRequest;
import com.rasoikatta.rasoitrack.entity.MealPrice;
import com.rasoikatta.rasoitrack.entity.MessFeeHistory;
import com.rasoikatta.rasoitrack.service.MessPricingService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/owner/pricing")
public class OwnerMessPricingController {

    private final MessPricingService messPricingService;

    public OwnerMessPricingController(MessPricingService messPricingService) {
        this.messPricingService = messPricingService;
    }

    @PostMapping("/mess-fee")
    public MessFeeHistory setMessFee(@RequestBody SetMessFeeRequest request) {
        return messPricingService.setMessFee(request);
    }

    @GetMapping("/mess-fee/history")
    public List<MessFeeHistory> getMessFeeHistory() {
        return messPricingService.getMessFeeHistory();
    }

    @PostMapping("/meal-prices")
    public MealPrice setMealPrice(@RequestBody SetMealPriceRequest request) {
        return messPricingService.setMealPrice(request);
    }

    @GetMapping("/meal-prices/history")
    public List<MealPrice> getMealPriceHistory() {
        return messPricingService.getMealPriceHistory();
    }

    @GetMapping("/meal-prices/history/{mealType}")
    public List<MealPrice> getMealPriceHistoryByType(
            @PathVariable String mealType) {
        return messPricingService.getMealPriceHistory(mealType);
    }
}
