
package com.rasoikatta.rasoitrack.event;

import com.rasoikatta.rasoitrack.service.BrevoEmailService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class BrevoEmailEventListener {

    private static final Logger logger =
            LoggerFactory.getLogger(BrevoEmailEventListener.class);

    private final BrevoEmailService brevoEmailService;

    public BrevoEmailEventListener(
            BrevoEmailService brevoEmailService
    ) {
        this.brevoEmailService = brevoEmailService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleEmailRequestedEvent(EmailRequestedEvent event) {

        try {
            brevoEmailService.sendTextEmail(
                    event.recipientEmail(),
                    event.recipientName(),
                    event.subject(),
                    event.textContent()
            );

        } catch (Exception exception) {
            logger.error(
                    "Email event processing failed: {}",
                    exception.getMessage()
            );
        }
    }
}
