
package com.rasoikatta.rasoitrack.controller;

import com.rasoikatta.rasoitrack.dto.RecordPaymentRequest;
import com.rasoikatta.rasoitrack.service.PaymentRecordingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/owner/bills")
public class OwnerPaymentController {

    private final PaymentRecordingService paymentRecordingService;

    public OwnerPaymentController(
            PaymentRecordingService paymentRecordingService) {
        this.paymentRecordingService = paymentRecordingService;
    }

    @PostMapping("/{billId}/payments")
    public ResponseEntity<?> recordPayment(
            @PathVariable Long billId,
            @Valid @RequestBody RecordPaymentRequest request,
            Authentication authentication) {

        try {
            Map<String, Object> response =
                    paymentRecordingService.recordPayment(
                            billId,
                            authentication.getName(),
                            request);

            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(response);

        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", ex.getMessage()));
        }
    }
}
