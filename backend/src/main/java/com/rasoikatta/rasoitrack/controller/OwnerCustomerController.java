
package com.rasoikatta.rasoitrack.controller;

import com.rasoikatta.rasoitrack.service.OwnerCustomerService;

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
}
