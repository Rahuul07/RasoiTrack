package com.rasoikatta.rasoitrack.controller;

import com.rasoikatta.rasoitrack.dto.ExtraItemPriceRequest;
import com.rasoikatta.rasoitrack.dto.ExtraItemRequest;
import com.rasoikatta.rasoitrack.dto.RecordExtraOrderRequest;
import com.rasoikatta.rasoitrack.service.ExtraItemService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/owner")
public class OwnerExtraItemController {

    private final ExtraItemService extraItemService;

    public OwnerExtraItemController(ExtraItemService extraItemService) {
        this.extraItemService = extraItemService;
    }

    @PostMapping("/extra-items")
    public ResponseEntity<?> createItem(
            @RequestBody ExtraItemRequest request,
            Authentication authentication) {

        try {
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(extraItemService.createItem(
                            request, authentication.getName()));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", exception.getMessage()));
        }
    }

    @GetMapping("/extra-items")
    public ResponseEntity<List<Map<String, Object>>> getAllItems() {

        return ResponseEntity.ok(extraItemService.getAllItems());
    }

    @GetMapping("/extra-items/available")
    public ResponseEntity<List<Map<String, Object>>> getAvailableItems() {

        return ResponseEntity.ok(extraItemService.getAvailableItems());
    }

    @PatchMapping("/extra-items/{itemId}/availability")
    public ResponseEntity<?> updateAvailability(
            @PathVariable Long itemId,
            @RequestParam Boolean available) {

        try {
            return ResponseEntity.ok(
                    extraItemService.updateAvailability(itemId, available));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", exception.getMessage()));
        }
    }

    @PostMapping("/extra-items/{itemId}/prices")
    public ResponseEntity<?> updatePrice(
            @PathVariable Long itemId,
            @RequestBody ExtraItemPriceRequest request,
            Authentication authentication) {

        try {
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(extraItemService.updatePrice(
                            itemId, request, authentication.getName()));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", exception.getMessage()));
        }
    }

    @GetMapping("/extra-items/{itemId}/prices")
    public ResponseEntity<?> getPriceHistory(@PathVariable Long itemId) {

        try {
            return ResponseEntity.ok(
                    extraItemService.getPriceHistory(itemId));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", exception.getMessage()));
        }
    }

    @PostMapping("/extra-orders")
    public ResponseEntity<?> recordOrder(
            @RequestBody RecordExtraOrderRequest request,
            Authentication authentication) {

        try {
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(extraItemService.recordOrder(
                            request, authentication.getName()));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", exception.getMessage()));
        }
    }

    @GetMapping("/extra-orders")
    public ResponseEntity<List<Map<String, Object>>> getAllOrders() {

        return ResponseEntity.ok(extraItemService.getAllOrders());
    }

    @GetMapping("/customers/{customerId}/extra-orders")
    public ResponseEntity<?> getCustomerOrders(
            @PathVariable Long customerId) {

        try {
            return ResponseEntity.ok(
                    extraItemService.getCustomerOrders(customerId));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", exception.getMessage()));
        }
    }
}