
package com.rasoikatta.rasoitrack.controller;

import com.rasoikatta.rasoitrack.service.BillConfirmationService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/owner/bills")
@CrossOrigin(origins = "http://localhost:5173")
public class OwnerBillConfirmationController {

    private final BillConfirmationService billConfirmationService;

    public OwnerBillConfirmationController(
            BillConfirmationService billConfirmationService) {
        this.billConfirmationService = billConfirmationService;
    }

    @PostMapping("/{billId}/confirm")
    public ResponseEntity<Map<String, Object>> confirmBill(
            @PathVariable Long billId,
            Authentication authentication) {

        try {
            Map<String, Object> response =
                    billConfirmationService.confirmBill(
                            billId, authentication.getName());

            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException exception) {

            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("message", exception.getMessage()));
        }
    }
}
