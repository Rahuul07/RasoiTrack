
package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.dto.CreateContactMessageRequest;
import com.rasoikatta.rasoitrack.dto.ContactMessageResponse;
import com.rasoikatta.rasoitrack.entity.ContactMessage;
import com.rasoikatta.rasoitrack.entity.Notification;
import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.event.EmailRequestedEvent;
import com.rasoikatta.rasoitrack.repository.ContactMessageRepository;
import com.rasoikatta.rasoitrack.repository.UserRepository;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class ContactMessageService {

    private final ContactMessageRepository repository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final ApplicationEventPublisher eventPublisher;

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    public ContactMessageService(
            ContactMessageRepository repository,
            UserRepository userRepository,
            NotificationService notificationService,
            ApplicationEventPublisher eventPublisher
    ) {
        this.repository = repository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public ContactMessageResponse submit(CreateContactMessageRequest request) {

        if (request == null) {
            throw new IllegalArgumentException(
                    "Contact message details are required.");
        }

        String fullName = clean(request.getFullName());
        String email = clean(request.getEmail());
        String phone = clean(request.getPhone());
        String subject = clean(request.getSubject());
        String message = clean(request.getMessage());

        if (fullName == null || fullName.length() > 100) {
            throw new IllegalArgumentException(
                    "Name is required and must not exceed 100 characters.");
        }

        if (email == null || email.length() > 150
                || !EMAIL_PATTERN.matcher(email).matches()) {
            throw new IllegalArgumentException(
                    "Please provide a valid email address.");
        }

        if (phone != null && phone.length() > 15) {
            throw new IllegalArgumentException(
                    "Phone number must not exceed 15 characters.");
        }

        if (subject != null && subject.length() > 200) {
            throw new IllegalArgumentException(
                    "Subject must not exceed 200 characters.");
        }

        if (message == null || message.length() > 10000) {
            throw new IllegalArgumentException(
                    "Message is required and must not exceed 10000 characters.");
        }

        ContactMessage contactMessage = new ContactMessage();

        contactMessage.setFullName(fullName);
        contactMessage.setEmail(email.toLowerCase(Locale.ROOT));
        contactMessage.setPhone(phone);
        contactMessage.setSubject(subject);
        contactMessage.setMessage(message);
        contactMessage.setStatus(ContactMessage.Status.PENDING);

        ContactMessage savedMessage = repository.save(contactMessage);

        // Notify all active Owners.
        notifyRole(
                User.Role.OWNER,
                savedMessage
        );

        // Notify all active Admins.
        notifyRole(
                User.Role.ADMIN,
                savedMessage
        );

        return new ContactMessageResponse(savedMessage);
    }

    private void notifyRole(
            User.Role role,
            ContactMessage contactMessage
    ) {
        List<User> recipients = userRepository.findAllByRole(role);

        String notificationTitle = "New contact message received";

        String notificationMessage =
                "New message from " + contactMessage.getFullName()
                + ". Subject: "
                + (contactMessage.getSubject() == null
                        ? "No subject"
                        : contactMessage.getSubject());

        String emailSubject =
                "New Rasoi Katta Contact Message";

        String emailContent =
                "A new contact message has been submitted on Rasoi Katta."
                + "\n\n"
                + "Sender: " + contactMessage.getFullName()
                + "\n"
                + "Email: " + contactMessage.getEmail()
                + "\n"
                + "Phone: "
                + (contactMessage.getPhone() == null
                        ? "Not provided"
                        : contactMessage.getPhone())
                + "\n"
                + "Subject: "
                + (contactMessage.getSubject() == null
                        ? "No subject"
                        : contactMessage.getSubject())
                + "\n\n"
                + "Message:\n"
                + contactMessage.getMessage()
                + "\n\n"
                + "Please log in to RasoiTrack to review this message.";

        for (User recipient : recipients) {

            if (recipient.getAccountStatus()
                    != User.AccountStatus.ACTIVE) {
                continue;
            }

            // Create an in-app notification.
            notificationService.createNotification(
                    recipient.getUserId(),
                    notificationTitle,
                    notificationMessage,
                    Notification.NotificationType.SYSTEM,
                    "CONTACT_MESSAGE",
                    contactMessage.getMessageId()
            );

            // Request an email after the database transaction commits.
            eventPublisher.publishEvent(
                    new EmailRequestedEvent(
                            recipient.getEmail(),
                            recipient.getFullName(),
                            emailSubject,
                            emailContent
                    )
            );
        }
    }

    @Transactional(readOnly = true)
    public List<ContactMessageResponse> getAllMessages() {
        return repository.findAllByOrderBySubmittedAtDesc()
                .stream()
                .map(ContactMessageResponse::new)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ContactMessageResponse> getMessagesByStatus(
            ContactMessage.Status status) {

        return repository.findAllByStatusOrderBySubmittedAtDesc(status)
                .stream()
                .map(ContactMessageResponse::new)
                .toList();
    }

    @Transactional
    public ContactMessageResponse updateStatus(
            Long messageId,
            ContactMessage.Status status) {

        if (status == null) {
            throw new IllegalArgumentException(
                    "A valid message status is required.");
        }

        ContactMessage contactMessage = repository.findById(messageId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Contact message not found."));

        contactMessage.setStatus(status);

        return new ContactMessageResponse(
                repository.save(contactMessage)
        );
    }

    private String clean(String value) {
        if (value == null) {
            return null;
        }

        String cleaned = value.trim();
        return cleaned.isEmpty() ? null : cleaned;
    }
}
