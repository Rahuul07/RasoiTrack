
package com.rasoikatta.rasoitrack.controller;

import com.rasoikatta.rasoitrack.dto.CreateMembershipRequest;
import com.rasoikatta.rasoitrack.dto.EndMembershipRequest;
import com.rasoikatta.rasoitrack.service.OwnerCustomerService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/owner/customers")
public class OwnerCustomerController {

    private final OwnerCustomerService ownerCustomerService;

    public OwnerCustomerController(
            OwnerCustomerService ownerCustomerService) {
        this.ownerCustomerService = ownerCustomerService;
    }

    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> getAllCustomers(
            @RequestParam(required = false) String search,
            Authentication authentication) {

        return ResponseEntity.ok(
                ownerCustomerService.getAllCustomers(search)
        );
    }

    @GetMapping("/{customerId}")
    public ResponseEntity<?> getCustomerProfile(
            @PathVariable Long customerId) {

        try {
            return ResponseEntity.ok(
                    ownerCustomerService.getCustomerProfile(customerId)
            );
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.notFound().build();
        }
    }

    @PostMapping("/{customerId}/memberships")
    public ResponseEntity<?> createMembership(
            @PathVariable Long customerId,
            @Valid @RequestBody CreateMembershipRequest request) {

        try {
            return ResponseEntity.status(201).body(
                    ownerCustomerService.createMembership(
                            customerId, request
                    )
            );
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(
                    Map.of("message", exception.getMessage())
            );
        }
    }

    @PostMapping("/{customerId}/memberships/{membershipId}/discontinuation")
    public ResponseEntity<?> endMembership(
            @PathVariable Long customerId,
            @PathVariable Long membershipId,
            @Valid @RequestBody EndMembershipRequest request,
            Authentication authentication) {

        return ResponseEntity.ok(
                ownerCustomerService.endMembership(
                        customerId,
                        membershipId,
                        request,
                        authentication.getName()
                )
        );
    }
}
