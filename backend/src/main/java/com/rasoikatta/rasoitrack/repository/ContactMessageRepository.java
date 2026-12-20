
package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.ContactMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ContactMessageRepository
        extends JpaRepository<ContactMessage, Long> {

    List<ContactMessage> findAllByOrderBySubmittedAtDesc();

    List<ContactMessage> findAllByStatusOrderBySubmittedAtDesc(
            ContactMessage.Status status
    );
}
