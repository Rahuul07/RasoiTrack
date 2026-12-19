
package com.rasoikatta.rasoitrack.controller;

import com.rasoikatta.rasoitrack.service.BillQueryService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/customer/bills")
@CrossOrigin(origins = "http://localhost:5173")
public class CustomerBillQueryController {

    private final BillQueryService billQueryService;

    public CustomerBillQueryController(BillQueryService billQueryService) {
        this.billQueryService = billQueryService;
    }

    @GetMapping
    public ResponseEntity<?> getMyBills(Authentication authentication) {

        try {
            List<Map<String, Object>> bills =
                    billQueryService.getBillsForCustomer(
                            authentication.getName());

            return ResponseEntity.ok(bills);

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("message", exception.getMessage()));
        }
    }

    @GetMapping("/{billId}")
    public ResponseEntity<?> getMyBill(
            @PathVariable Long billId,
            Authentication authentication) {

        try {
            Map<String, Object> bill =
                    billQueryService.getBillForCustomer(
                            billId, authentication.getName());

            return ResponseEntity.ok(bill);

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("message", exception.getMessage()));
        }
    }
}
