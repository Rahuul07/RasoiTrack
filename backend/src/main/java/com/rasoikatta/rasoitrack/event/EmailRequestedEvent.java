
package com.rasoikatta.rasoitrack.event;

public record EmailRequestedEvent(
        String recipientEmail,
        String recipientName,
        String subject,
        String textContent
) {
}
