
package com.rasoikatta.rasoitrack.dto;

import com.rasoikatta.rasoitrack.entity.ContactMessage;
import java.time.LocalDateTime;

public class ContactMessageResponse {

    private Long messageId;
    private String fullName;
    private String email;
    private String phone;
    private String subject;
    private String message;
    private String status;
    private LocalDateTime submittedAt;

    public ContactMessageResponse(ContactMessage contactMessage) {
        this.messageId = contactMessage.getMessageId();
        this.fullName = contactMessage.getFullName();
        this.email = contactMessage.getEmail();
        this.phone = contactMessage.getPhone();
        this.subject = contactMessage.getSubject();
        this.message = contactMessage.getMessage();
        this.status = contactMessage.getStatus().name();
        this.submittedAt = contactMessage.getSubmittedAt();
    }

    public Long getMessageId() {
        return messageId;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public String getSubject() {
        return subject;
    }

    public String getMessage() {
        return message;
    }

    public String getStatus() {
        return status;
    }

    public LocalDateTime getSubmittedAt() {
        return submittedAt;
    }
}
