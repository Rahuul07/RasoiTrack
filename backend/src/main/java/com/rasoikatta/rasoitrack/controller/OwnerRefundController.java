
package com.rasoikatta.rasoitrack.controller;

import com.rasoikatta.rasoitrack.dto.RecordRefundRequest;
import com.rasoikatta.rasoitrack.dto.RefundResponse;
import com.rasoikatta.rasoitrack.entity.Refund;
import com.rasoikatta.rasoitrack.service.RefundService;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/owner")
public class OwnerRefundController {

    private final RefundService refundService;

    public OwnerRefundController(RefundService refundService) {
        this.refundService = refundService;
    }

    @PostMapping("/bills/{billId}/refunds")
    public ResponseEntity<?> recordRefund(
            @PathVariable Long billId,
            @Valid @RequestBody RecordRefundRequest request,
            Authentication authentication
    ) {
        try {
            RefundResponse response = refundService.recordRefund(
                    billId,
                    request,
                    authentication.getName()
            );

            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(
                    java.util.Map.of("message", exception.getMessage())
            );
        }
    }

    @GetMapping("/customers/{customerId}/refunds")
    public ResponseEntity<List<RefundResponse>> getCustomerRefunds(
            @PathVariable Long customerId
    ) {
        return ResponseEntity.ok(
                refundService.getCustomerRefunds(customerId)
        );
    }

    @GetMapping("/bills/{billId}/refunds")
    public ResponseEntity<List<RefundResponse>> getBillRefunds(
            @PathVariable Long billId
    ) {
        return ResponseEntity.ok(
                refundService.getBillRefunds(billId)
        );
    }

    @PatchMapping("/refunds/{refundId}/status")
    public ResponseEntity<?> updateRefundStatus(
            @PathVariable Long refundId,
            @RequestParam Refund.RefundStatus status,
            Authentication authentication
    ) {
        try {
            RefundResponse response = refundService.updateRefundStatus(
                    refundId,
                    status,
                    authentication.getName()
            );

            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(
                    java.util.Map.of("message", exception.getMessage())
            );
        }
    }
}
