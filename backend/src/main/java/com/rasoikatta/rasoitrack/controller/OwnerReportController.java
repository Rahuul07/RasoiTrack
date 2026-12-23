
package com.rasoikatta.rasoitrack.controller;

import com.rasoikatta.rasoitrack.service.OwnerReportService;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/owner/reports")
public class OwnerReportController {

    private final OwnerReportService ownerReportService;

    public OwnerReportController(
            OwnerReportService ownerReportService) {
        this.ownerReportService = ownerReportService;
    }

    @GetMapping("/summary")
    public ResponseEntity<?> getReports(
            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate startDate,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate endDate,

            Authentication authentication) {

        try {
            Map<String, Object> response =
                    ownerReportService.getOwnerReports(
                            startDate,
                            endDate,
                            authentication.getName());

            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException exception) {

            return ResponseEntity.badRequest().body(
                    Map.of("message", exception.getMessage()));
        }
    }
}
