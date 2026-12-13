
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
            .map(this::ownerResponse)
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
                    "owner", ownerResponse(owner)
                )
            );

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                Map.of("message", exception.getMessage())
            );
        }
    }

    // Return safe Owner information without password hashes.
    private Map<String, Object> ownerResponse(User owner) {

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("userId", owner.getUserId());
        response.put("fullName", owner.getFullName());
        response.put("email", owner.getEmail());
        response.put("phone", owner.getPhone());
        response.put("role", owner.getRole().name());
        response.put("accountStatus", owner.getAccountStatus().name());

        return response;
    }
}
