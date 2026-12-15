package com.rasoikatta.rasoitrack.controller;

import com.rasoikatta.rasoitrack.dto.CustomerAttendanceResponse;
import com.rasoikatta.rasoitrack.service.CustomerAttendanceService;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/customer/attendance")
public class CustomerAttendanceController {

    private final CustomerAttendanceService customerAttendanceService;

    public CustomerAttendanceController(
            CustomerAttendanceService customerAttendanceService
    ) {
        this.customerAttendanceService = customerAttendanceService;
    }

    @GetMapping
    public ResponseEntity<?> getMyAttendance(
            Authentication authentication,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate startDate,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate endDate
    ) {
        try {
            List<CustomerAttendanceResponse> attendance =
                    customerAttendanceService.getMyAttendance(
                            authentication.getName(),
                            startDate,
                            endDate
                    );

            return ResponseEntity.ok(attendance);

        } catch (IllegalArgumentException exception) {
            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("message", exception.getMessage()));
        }
    }
}