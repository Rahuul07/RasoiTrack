
package com.rasoikatta.rasoitrack.controller;

import com.rasoikatta.rasoitrack.dto.RefundResponse;
import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.repository.UserRepository;
import com.rasoikatta.rasoitrack.service.RefundService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.Authentication;

import java.util.List;

@RestController
@RequestMapping("/api/customer/refunds")
public class CustomerRefundController {

    private final RefundService refundService;
    private final UserRepository userRepository;

    public CustomerRefundController(
            RefundService refundService,
            UserRepository userRepository
    ) {
        this.refundService = refundService;
        this.userRepository = userRepository;
    }

    @GetMapping
    public ResponseEntity<?> getMyRefunds(Authentication authentication) {

        User customer = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Customer account not found."
                ));

        List<RefundResponse> refunds =
                refundService.getCustomerRefunds(customer.getUserId());

        return ResponseEntity.ok(refunds);
    }
}
