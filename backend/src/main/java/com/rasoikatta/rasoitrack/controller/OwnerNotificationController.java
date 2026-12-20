
package com.rasoikatta.rasoitrack.controller;

import com.rasoikatta.rasoitrack.dto.CreateNotificationRequest;
import com.rasoikatta.rasoitrack.dto.NotificationResponse;
import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.repository.UserRepository;
import com.rasoikatta.rasoitrack.service.NotificationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/owner")
public class OwnerNotificationController {

    private final NotificationService notificationService;
    private final UserRepository userRepository;

    public OwnerNotificationController(
            NotificationService notificationService,
            UserRepository userRepository
    ) {
        this.notificationService = notificationService;
        this.userRepository = userRepository;
    }

    private User getCurrentOwner(Authentication authentication) {
        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new IllegalArgumentException("Owner not found.")
                );
    }

    @PostMapping("/customers/{customerId}/notifications")
    public ResponseEntity<NotificationResponse> sendNotification(
            @PathVariable Long customerId,
            @Valid @RequestBody CreateNotificationRequest request,
            Authentication authentication
    ) {
        getCurrentOwner(authentication);

        return ResponseEntity.ok(
                notificationService.createNotification(customerId, request)
        );
    }

    @GetMapping("/notifications")
    public ResponseEntity<List<NotificationResponse>> getNotifications(
            Authentication authentication
    ) {
        User owner = getCurrentOwner(authentication);

        return ResponseEntity.ok(
                notificationService.getNotifications(owner.getUserId())
        );
    }

    @GetMapping("/notifications/unread")
    public ResponseEntity<List<NotificationResponse>> getUnreadNotifications(
            Authentication authentication
    ) {
        User owner = getCurrentOwner(authentication);

        return ResponseEntity.ok(
                notificationService.getUnreadNotifications(owner.getUserId())
        );
    }

    @GetMapping("/notifications/unread-count")
    public ResponseEntity<Map<String, Long>> getUnreadCount(
            Authentication authentication
    ) {
        User owner = getCurrentOwner(authentication);

        return ResponseEntity.ok(
                Map.of(
                        "unreadCount",
                        notificationService.getUnreadCount(owner.getUserId())
                )
        );
    }

    @PatchMapping("/notifications/{notificationId}/read")
    public ResponseEntity<NotificationResponse> markAsRead(
            @PathVariable Long notificationId,
            Authentication authentication
    ) {
        User owner = getCurrentOwner(authentication);

        return ResponseEntity.ok(
                notificationService.markAsRead(
                        notificationId, owner.getUserId()
                )
        );
    }

    @PatchMapping("/notifications/read-all")
    public ResponseEntity<Map<String, Integer>> markAllAsRead(
            Authentication authentication
    ) {
        User owner = getCurrentOwner(authentication);

        return ResponseEntity.ok(
                Map.of(
                        "updatedCount",
                        notificationService.markAllAsRead(owner.getUserId())
                )
        );
    }
}
