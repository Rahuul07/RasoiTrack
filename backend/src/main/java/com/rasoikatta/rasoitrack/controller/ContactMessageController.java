
package com.rasoikatta.rasoitrack.controller;

import com.rasoikatta.rasoitrack.dto.CreateContactMessageRequest;
import com.rasoikatta.rasoitrack.dto.ContactMessageResponse;
import com.rasoikatta.rasoitrack.entity.ContactMessage;
import com.rasoikatta.rasoitrack.service.ContactMessageService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class ContactMessageController {

    private final ContactMessageService service;

    public ContactMessageController(ContactMessageService service) {
        this.service = service;
    }

    // Public contact form submission.
    @PostMapping("/contact")
    public ResponseEntity<ContactMessageResponse> submit(
            @RequestBody CreateContactMessageRequest request) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.submit(request));
    }

    // Owner and Admin can view all contact messages.
    @PreAuthorize("hasAnyRole('OWNER', 'ADMIN')")
    @GetMapping({"/owner/contact-messages", "/admin/contact-messages"})
    public ResponseEntity<List<ContactMessageResponse>> getAllMessages() {

        return ResponseEntity.ok(service.getAllMessages());
    }

    // Owner and Admin can filter messages by status.
    @PreAuthorize("hasAnyRole('OWNER', 'ADMIN')")
    @GetMapping({
            "/owner/contact-messages/status/{status}",
            "/admin/contact-messages/status/{status}"
    })
    public ResponseEntity<List<ContactMessageResponse>> getMessagesByStatus(
            @PathVariable String status) {

        ContactMessage.Status messageStatus = parseStatus(status);

        return ResponseEntity.ok(
                service.getMessagesByStatus(messageStatus)
        );
    }

    // Owner and Admin can update a message status.
    @PreAuthorize("hasAnyRole('OWNER', 'ADMIN')")
    @PatchMapping({
            "/owner/contact-messages/{messageId}/status",
            "/admin/contact-messages/{messageId}/status"
    })
    public ResponseEntity<ContactMessageResponse> updateStatus(
            @PathVariable Long messageId,
            @RequestParam String status) {

        return ResponseEntity.ok(
                service.updateStatus(
                        messageId,
                        parseStatus(status)
                )
        );
    }

    private ContactMessage.Status parseStatus(String status) {

        try {
            return ContactMessage.Status.valueOf(
                    status.trim().toUpperCase()
            );
        } catch (Exception exception) {
            throw new IllegalArgumentException(
                    "Invalid status. Allowed values: PENDING, READ, REPLIED.");
        }
    }
}
