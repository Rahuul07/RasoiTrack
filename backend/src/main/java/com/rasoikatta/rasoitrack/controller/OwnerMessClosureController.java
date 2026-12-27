package com.rasoikatta.rasoitrack.controller;

import com.rasoikatta.rasoitrack.dto.CreateMessClosureRequest;
import com.rasoikatta.rasoitrack.service.MessClosureService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/owner/mess-closures")
public class OwnerMessClosureController {

    private final MessClosureService messClosureService;

    public OwnerMessClosureController(MessClosureService messClosureService) {
        this.messClosureService = messClosureService;
    }

    @PostMapping
    public ResponseEntity<?> createClosure(
            @Valid @RequestBody CreateMessClosureRequest request,
            Authentication authentication) {
        try {
            return ResponseEntity.status(HttpStatus.CREATED).body(
                    messClosureService.createClosure(request, authentication.getName()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("message", ex.getMessage()));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", ex.getMessage()));
        }
    }

    @GetMapping
    public ResponseEntity<?> getClosures(Authentication authentication) {
        try {
            return ResponseEntity.ok(
                    messClosureService.getClosures(authentication.getName()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("message", ex.getMessage()));
        }
    }

    @PostMapping("/process-pending")
    public ResponseEntity<?> processPending(Authentication authentication) {
        try {
            return ResponseEntity.ok(
                    messClosureService.processPending(authentication.getName()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("message", ex.getMessage()));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", ex.getMessage()));
        }
    }

    @PatchMapping("/{closureId}/cancel")
    public ResponseEntity<?> cancelClosure(
            @PathVariable Long closureId,
            Authentication authentication) {
        try {
            return ResponseEntity.ok(
                    messClosureService.cancelClosure(closureId, authentication.getName()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("message", ex.getMessage()));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", ex.getMessage()));
        }
    }
}
