
package com.rasoikatta.rasoitrack.controller;

import com.rasoikatta.rasoitrack.dto.GenerateDailyChargesRequest;
import com.rasoikatta.rasoitrack.service.DailyMessChargeService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/owner/bills")
public class OwnerDailyMessChargeController {

    private final DailyMessChargeService dailyMessChargeService;

    public OwnerDailyMessChargeController(
            DailyMessChargeService dailyMessChargeService) {
        this.dailyMessChargeService = dailyMessChargeService;
    }

    @PostMapping("/{billId}/daily-charges/generate")
    public ResponseEntity<?> generateDailyCharges(
            @PathVariable Long billId,
            @Valid @RequestBody GenerateDailyChargesRequest request,
            Authentication authentication) {

        try {
            Map<String, Object> response =
                    dailyMessChargeService.generateDailyCharges(
                            billId,
                            authentication.getName(),
                            request);

            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", ex.getMessage()));
        }
    }
}
