
package com.rasoikatta.rasoitrack.controller;

import com.rasoikatta.rasoitrack.dto.NotificationResponse;
import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.repository.UserRepository;
import com.rasoikatta.rasoitrack.service.NotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/customer/notifications")
public class CustomerNotificationController {

    private final NotificationService notificationService;
    private final UserRepository userRepository;

    public CustomerNotificationController(
            NotificationService notificationService,
            UserRepository userRepository
    ) {
        this.notificationService = notificationService;
        this.userRepository = userRepository;
    }

    private User getCurrentCustomer(Authentication authentication) {
        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new IllegalArgumentException("Customer not found.")
                );
    }

    @GetMapping
    public ResponseEntity<List<NotificationResponse>> getNotifications(
            Authentication authentication
    ) {
        User customer = getCurrentCustomer(authentication);

        return ResponseEntity.ok(
                notificationService.getNotifications(customer.getUserId())
        );
    }

    @GetMapping("/unread")
    public ResponseEntity<List<NotificationResponse>> getUnreadNotifications(
            Authentication authentication
    ) {
        User customer = getCurrentCustomer(authentication);

        return ResponseEntity.ok(
                notificationService.getUnreadNotifications(customer.getUserId())
        );
    }

    @GetMapping("/unread-count")
    public ResponseEntity<Map<String, Long>> getUnreadCount(
            Authentication authentication
    ) {
        User customer = getCurrentCustomer(authentication);

        return ResponseEntity.ok(
                Map.of(
                        "unreadCount",
                        notificationService.getUnreadCount(customer.getUserId())
                )
        );
    }

    @PatchMapping("/{notificationId}/read")
    public ResponseEntity<NotificationResponse> markAsRead(
            @PathVariable Long notificationId,
            Authentication authentication
    ) {
        User customer = getCurrentCustomer(authentication);

        return ResponseEntity.ok(
                notificationService.markAsRead(
                        notificationId, customer.getUserId()
                )
        );
    }

    @PatchMapping("/read-all")
    public ResponseEntity<Map<String, Integer>> markAllAsRead(
            Authentication authentication
    ) {
        User customer = getCurrentCustomer(authentication);

        return ResponseEntity.ok(
                Map.of(
                        "updatedCount",
                        notificationService.markAllAsRead(customer.getUserId())
                )
        );
    }
}
