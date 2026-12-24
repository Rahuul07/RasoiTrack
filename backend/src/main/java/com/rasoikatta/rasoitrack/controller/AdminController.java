package com.rasoikatta.rasoitrack.controller;

import com.rasoikatta.rasoitrack.dto.CreateOwnerRequest;
import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.service.UserService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final UserService userService;

    public AdminController(UserService userService) {
        this.userService = userService;
    }

    // Admin creates an Owner.
    @PostMapping("/owners")
    public ResponseEntity<?> createOwner(
            @Valid @RequestBody CreateOwnerRequest request) {

        try {
            User owner = userService.createOwner(request);

            return ResponseEntity.status(HttpStatus.CREATED).body(
                Map.of(
                    "message", "Owner account created successfully.",
                    "userId", owner.getUserId(),
                    "fullName", owner.getFullName(),
                    "email", owner.getEmail(),
                    "role", owner.getRole().name()
                )
            );

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(
                Map.of("message", exception.getMessage())
            );
        }
    }

    // Admin views all Owners.
    @GetMapping("/owners")
    public ResponseEntity<List<Map<String, Object>>> getAllOwners() {

        List<Map<String, Object>> owners = userService.getAllOwners()
            .stream()
            .map(this::userResponse)
            .toList();

        return ResponseEntity.ok(owners);
    }

    // Admin activates or deactivates an Owner.
    @PatchMapping("/owners/{ownerId}/status")
    public ResponseEntity<?> updateOwnerStatus(
            @PathVariable Long ownerId,
            @RequestParam boolean active) {

        try {
            User owner = userService.updateOwnerStatus(ownerId, active);

            return ResponseEntity.ok(
                Map.of(
                    "message", active
                        ? "Owner account activated successfully."
                        : "Owner account deactivated successfully.",
                    "owner", userResponse(owner)
                )
            );

        } catch (IllegalStateException exception) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(
                Map.of("message", exception.getMessage())
            );

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                Map.of("message", exception.getMessage())
            );
        }
    }

    // Admin views all Customers.
    @GetMapping("/customers")
    public ResponseEntity<List<Map<String, Object>>> getAllCustomers() {

        List<Map<String, Object>> customers = userService.getAllCustomers()
            .stream()
            .map(this::userResponse)
            .toList();

        return ResponseEntity.ok(customers);
    }

    // Admin activates or deactivates a Customer.
    @PatchMapping("/customers/{customerId}/status")
    public ResponseEntity<?> updateCustomerStatus(
            @PathVariable Long customerId,
            @RequestParam boolean active) {

        try {
            User customer = userService.updateCustomerStatus(
                customerId, active
            );

            return ResponseEntity.ok(
                Map.of(
                    "message", active
                        ? "Customer account activated successfully."
                        : "Customer account deactivated successfully.",
                    "customer", userResponse(customer)
                )
            );

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                Map.of("message", exception.getMessage())
            );
        }
    }

    // Safe response: never expose password hashes.
    private Map<String, Object> userResponse(User user) {

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("userId", user.getUserId());
        response.put("fullName", user.getFullName());
        response.put("email", user.getEmail());
        response.put("phone", user.getPhone());
        response.put("role", user.getRole().name());
        response.put("accountStatus", user.getAccountStatus().name());

        return response;
    }
}