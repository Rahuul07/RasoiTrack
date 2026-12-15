
package com.rasoikatta.rasoitrack.controller;

import com.rasoikatta.rasoitrack.dto.AbsenceRequestResponse;
import com.rasoikatta.rasoitrack.dto.CreateAbsenceRequest;
import com.rasoikatta.rasoitrack.service.CustomerAbsenceService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/customer/absence-requests")
public class CustomerAbsenceController {

    private final CustomerAbsenceService absenceService;

    public CustomerAbsenceController(CustomerAbsenceService absenceService) {
        this.absenceService = absenceService;
    }

    @PostMapping
    public ResponseEntity<?> createRequest(
            @Valid @RequestBody CreateAbsenceRequest request,
            Authentication authentication) {

        try {
            AbsenceRequestResponse response =
                    absenceService.createRequest(
                            request,
                            authentication.getName());

            return ResponseEntity.status(HttpStatus.CREATED).body(response);

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(exception.getMessage());
        }
    }

    @GetMapping
    public ResponseEntity<?> getMyRequests(Authentication authentication) {

        try {
            List<AbsenceRequestResponse> requests =
                    absenceService.getMyRequests(authentication.getName());

            return ResponseEntity.ok(requests);

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(exception.getMessage());
        }
    }
}
