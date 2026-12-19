
package com.rasoikatta.rasoitrack.controller;

import com.rasoikatta.rasoitrack.dto.GenerateMonthlyBillRequest;
import com.rasoikatta.rasoitrack.dto.MonthlyBillResponse;
import com.rasoikatta.rasoitrack.service.MonthlyBillService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/owner/bills")
@CrossOrigin(origins = "http://localhost:5173")
public class OwnerMonthlyBillController {

    private final MonthlyBillService monthlyBillService;

    public OwnerMonthlyBillController(
            MonthlyBillService monthlyBillService) {
        this.monthlyBillService = monthlyBillService;
    }

    @PostMapping("/monthly")
    public ResponseEntity<?> generateMonthlyBill(
            @Valid @RequestBody GenerateMonthlyBillRequest request) {

        try {
            MonthlyBillResponse response =
                    monthlyBillService.generateMonthlyBill(request);

            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(response);

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", exception.getMessage()));
        }
    }
}
