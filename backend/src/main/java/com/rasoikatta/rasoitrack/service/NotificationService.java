
package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.dto.CreateNotificationRequest;
import com.rasoikatta.rasoitrack.dto.NotificationResponse;
import com.rasoikatta.rasoitrack.entity.Notification;
import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.repository.NotificationRepository;
import com.rasoikatta.rasoitrack.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    public NotificationService(
            NotificationRepository notificationRepository,
            UserRepository userRepository
    ) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    // Existing manual notification method remains available.
    @Transactional
    public NotificationResponse createNotification(
            Long recipientUserId,
            CreateNotificationRequest request
    ) {
        return createNotification(
                recipientUserId,
                request.getTitle(),
                request.getMessage(),
                request.getNotificationType(),
                request.getRelatedEntityType(),
                request.getRelatedEntityId()
        );
    }

    // Reusable method for automatic notifications from other services.
    @Transactional
    public NotificationResponse createNotification(
            Long recipientUserId,
            String title,
            String message,
            Notification.NotificationType notificationType,
            String relatedEntityType,
            Long relatedEntityId
    ) {
        User recipient = userRepository.findById(recipientUserId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Recipient not found.")
                );

        Notification notification = new Notification();
        notification.setRecipientUser(recipient);
        notification.setTitle(title.trim());
        notification.setMessage(message.trim());
        notification.setNotificationType(notificationType);
        notification.setRelatedEntityType(relatedEntityType);
        notification.setRelatedEntityId(relatedEntityId);
        notification.setIsRead(false);

        return NotificationResponse.fromEntity(
                notificationRepository.save(notification)
        );
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> getNotifications(Long userId) {
        return notificationRepository
                .findAllByRecipientUser_UserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(NotificationResponse::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> getUnreadNotifications(Long userId) {
        return notificationRepository
                .findAllByRecipientUser_UserIdAndIsReadOrderByCreatedAtDesc(
                        userId, false
                )
                .stream()
                .map(NotificationResponse::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public long getUnreadCount(Long userId) {
        return notificationRepository.countByRecipientUser_UserIdAndIsRead(
                userId, false
        );
    }

    @Transactional
    public NotificationResponse markAsRead(Long notificationId, Long userId) {
        Notification notification = notificationRepository
                .findByNotificationIdAndRecipientUser_UserId(
                        notificationId, userId
                )
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Notification not found."
                        )
                );

        if (!Boolean.TRUE.equals(notification.getIsRead())) {
            notification.setIsRead(true);
            notification.setReadAt(LocalDateTime.now());
        }

        return NotificationResponse.fromEntity(
                notificationRepository.save(notification)
        );
    }

    @Transactional
    public int markAllAsRead(Long userId) {
        List<Notification> unread = notificationRepository
                .findAllByRecipientUser_UserIdAndIsReadOrderByCreatedAtDesc(
                        userId, false
                );

        LocalDateTime now = LocalDateTime.now();

        for (Notification notification : unread) {
            notification.setIsRead(true);
            notification.setReadAt(now);
        }

        notificationRepository.saveAll(unread);
        return unread.size();
    }
}
