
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
@RequestMapping("/api/admin/notifications")
public class AdminNotificationController {

    private final NotificationService notificationService;
    private final UserRepository userRepository;

    public AdminNotificationController(
            NotificationService notificationService,
            UserRepository userRepository
    ) {
        this.notificationService = notificationService;
        this.userRepository = userRepository;
    }

    private User getCurrentAdmin(Authentication authentication) {
        User admin = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new IllegalArgumentException("Admin not found.")
                );

        if (admin.getRole() != User.Role.ADMIN
                || admin.getAccountStatus() != User.AccountStatus.ACTIVE) {
            throw new IllegalArgumentException("Active Admin access required.");
        }

        return admin;
    }

    @GetMapping
    public ResponseEntity<List<NotificationResponse>> getNotifications(
            Authentication authentication
    ) {
        User admin = getCurrentAdmin(authentication);

        return ResponseEntity.ok(
                notificationService.getNotifications(admin.getUserId())
        );
    }

    @GetMapping("/unread")
    public ResponseEntity<List<NotificationResponse>> getUnreadNotifications(
            Authentication authentication
    ) {
        User admin = getCurrentAdmin(authentication);

        return ResponseEntity.ok(
                notificationService.getUnreadNotifications(admin.getUserId())
        );
    }

    @GetMapping("/unread-count")
    public ResponseEntity<Map<String, Long>> getUnreadCount(
            Authentication authentication
    ) {
        User admin = getCurrentAdmin(authentication);

        return ResponseEntity.ok(
                Map.of(
                        "unreadCount",
                        notificationService.getUnreadCount(admin.getUserId())
                )
        );
    }

    @PatchMapping("/{notificationId}/read")
    public ResponseEntity<NotificationResponse> markAsRead(
            @PathVariable Long notificationId,
            Authentication authentication
    ) {
        User admin = getCurrentAdmin(authentication);

        return ResponseEntity.ok(
                notificationService.markAsRead(
                        notificationId,
                        admin.getUserId()
                )
        );
    }

    @PatchMapping("/read-all")
    public ResponseEntity<Map<String, Integer>> markAllAsRead(
            Authentication authentication
    ) {
        User admin = getCurrentAdmin(authentication);

        return ResponseEntity.ok(
                Map.of(
                        "updatedCount",
                        notificationService.markAllAsRead(admin.getUserId())
                )
        );
    }
}
