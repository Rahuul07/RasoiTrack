
package com.rasoikatta.rasoitrack.controller;

import com.rasoikatta.rasoitrack.dto.AbsenceRequestResponse;
import com.rasoikatta.rasoitrack.dto.ReviewAbsenceRequest;
import com.rasoikatta.rasoitrack.service.OwnerAbsenceService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/owner/absence-requests")
public class OwnerAbsenceController {

    private final OwnerAbsenceService absenceService;

    public OwnerAbsenceController(OwnerAbsenceService absenceService) {
        this.absenceService = absenceService;
    }

    @GetMapping("/pending")
    public ResponseEntity<?> getPendingRequests(
            Authentication authentication) {

        try {
            List<AbsenceRequestResponse> requests =
                    absenceService.getPendingRequests(
                            authentication.getName());

            return ResponseEntity.ok(requests);

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(exception.getMessage());
        }
    }

    @GetMapping
    public ResponseEntity<?> getAllRequests(
            Authentication authentication) {

        try {
            List<AbsenceRequestResponse> requests =
                    absenceService.getAllRequests(
                            authentication.getName());

            return ResponseEntity.ok(requests);

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(exception.getMessage());
        }
    }

    @PatchMapping("/{requestId}/review")
    public ResponseEntity<?> reviewRequest(
            @PathVariable Long requestId,
            @Valid @RequestBody ReviewAbsenceRequest request,
            Authentication authentication) {

        try {
            AbsenceRequestResponse response =
                    absenceService.reviewRequest(
                            requestId,
                            request,
                            authentication.getName());

            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(exception.getMessage());
        }
    }
}
