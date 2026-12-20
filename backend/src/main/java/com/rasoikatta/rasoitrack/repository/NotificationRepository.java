
package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NotificationRepository
        extends JpaRepository<Notification, Long> {

    List<Notification> findAllByRecipientUser_UserIdOrderByCreatedAtDesc(
            Long userId
    );

    List<Notification> findAllByRecipientUser_UserIdAndIsReadOrderByCreatedAtDesc(
            Long userId,
            Boolean isRead
    );

    Optional<Notification> findByNotificationIdAndRecipientUser_UserId(
            Long notificationId,
            Long userId
    );

    long countByRecipientUser_UserIdAndIsRead(
            Long userId,
            Boolean isRead
    );

    boolean existsByRecipientUser_UserIdAndRelatedEntityTypeAndRelatedEntityId(
            Long userId,
            String relatedEntityType,
            Long relatedEntityId
    );
}
