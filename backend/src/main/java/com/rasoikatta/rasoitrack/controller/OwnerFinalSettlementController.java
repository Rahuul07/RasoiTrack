
package com.rasoikatta.rasoitrack.controller;

import com.rasoikatta.rasoitrack.dto.FinalSettlementResponse;
import com.rasoikatta.rasoitrack.dto.GenerateFinalSettlementRequest;
import com.rasoikatta.rasoitrack.service.FinalSettlementService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/owner/customers")
public class OwnerFinalSettlementController {

    private final FinalSettlementService finalSettlementService;

    public OwnerFinalSettlementController(
            FinalSettlementService finalSettlementService) {
        this.finalSettlementService = finalSettlementService;
    }

    @PostMapping("/{customerId}/final-settlement")
    public ResponseEntity<?> generateFinalSettlement(
            @PathVariable Long customerId,
            @Valid @RequestBody GenerateFinalSettlementRequest request,
            Authentication authentication) {

        try {
            FinalSettlementResponse response =
                    finalSettlementService.generateFinalSettlement(
                            customerId,
                            request,
                            authentication.getName());

            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", ex.getMessage()));
        }
    }
}
