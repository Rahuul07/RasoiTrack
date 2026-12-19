
package com.rasoikatta.rasoitrack.controller;

import com.rasoikatta.rasoitrack.dto.AbsenceDeductionEvaluationResponse;
import com.rasoikatta.rasoitrack.service.AbsenceDeductionService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/owner/absence-requests")
public class OwnerAbsenceEvaluationController {

    private final AbsenceDeductionService absenceDeductionService;

    public OwnerAbsenceEvaluationController(
            AbsenceDeductionService absenceDeductionService
    ) {
        this.absenceDeductionService = absenceDeductionService;
    }

    @PostMapping("/{requestId}/evaluate")
    public ResponseEntity<?> evaluateAbsenceRequest(
            @PathVariable Long requestId,
            Authentication authentication
    ) {
        try {
            AbsenceDeductionEvaluationResponse response =
                    absenceDeductionService.evaluateRequest(
                            requestId,
                            authentication.getName()
                    );

            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException exception) {

            return ResponseEntity.badRequest().body(
                    exception.getMessage()
            );

        } catch (IllegalStateException exception) {

            return ResponseEntity.status(HttpStatus.CONFLICT).body(
                    exception.getMessage()
            );
        }
    }
}
