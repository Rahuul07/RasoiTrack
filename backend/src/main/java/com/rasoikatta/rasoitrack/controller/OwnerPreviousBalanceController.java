package com.rasoikatta.rasoitrack.controller;

import com.rasoikatta.rasoitrack.service.PreviousBalanceService;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Map;

import org.springframework.security.core.Authentication;

@RestController
@RequestMapping("/api/owner/customers")
public class OwnerPreviousBalanceController {

    private final PreviousBalanceService previousBalanceService;

    public OwnerPreviousBalanceController(
            PreviousBalanceService previousBalanceService) {
        this.previousBalanceService = previousBalanceService;
    }

    @GetMapping("/{customerId}/previous-balance")
    public Map<String, Object> calculatePreviousBalance(
            @PathVariable Long customerId,
            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate beforeDate,
            Authentication authentication) {

        return previousBalanceService.calculatePreviousBalance(
                customerId,
                beforeDate,
                authentication.getName());
    }
}