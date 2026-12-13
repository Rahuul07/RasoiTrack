
package com.rasoikatta.rasoitrack.controller;

import com.rasoikatta.rasoitrack.dto.CreateOwnerRequest;
import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.service.UserService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final UserService userService;

    public AdminController(UserService userService) {
        this.userService = userService;
    }

    // Admin creates a new Owner account.
    @PostMapping("/owners")
    public ResponseEntity<Map<String, Object>> createOwner(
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
}
