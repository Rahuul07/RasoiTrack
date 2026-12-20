
package com.rasoikatta.rasoitrack.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@Service
public class BrevoEmailService {

    private static final Logger logger =
            LoggerFactory.getLogger(BrevoEmailService.class);

    private static final String BREVO_API_URL =
            "https://api.brevo.com/v3/smtp/email";

    @Value("${app.brevo.api-key:}")
    private String apiKey;

    @Value("${app.brevo.sender-email:}")
    private String senderEmail;

    @Value("${app.brevo.sender-name:Rasoi Katta}")
    private String senderName;

    private final HttpClient httpClient;

    public BrevoEmailService() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public void sendTextEmail(
            String recipientEmail,
            String recipientName,
            String subject,
            String textContent
    ) {

        if (apiKey == null || apiKey.isBlank()
                || senderEmail == null || senderEmail.isBlank()) {

            logger.warn(
                    "Brevo email skipped because API key or sender email is not configured."
            );
            return;
        }

        if (recipientEmail == null || recipientEmail.isBlank()) {
            logger.warn("Brevo email skipped because recipient email is missing.");
            return;
        }

        try {
            StringBuilder recipient = new StringBuilder();
            recipient.append("{\"email\":\"")
                    .append(escapeJson(recipientEmail))
                    .append("\"");

            if (recipientName != null && !recipientName.isBlank()) {
                recipient.append(",\"name\":\"")
                        .append(escapeJson(recipientName))
                        .append("\"");
            }

            recipient.append("}");

            String requestBody =
                    "{"
                    + "\"sender\":{"
                    + "\"name\":\"" + escapeJson(senderName) + "\","
                    + "\"email\":\"" + escapeJson(senderEmail) + "\""
                    + "},"
                    + "\"to\":[" + recipient + "],"
                    + "\"subject\":\"" + escapeJson(subject) + "\","
                    + "\"textContent\":\"" + escapeJson(textContent) + "\""
                    + "}";

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(BREVO_API_URL))
                    .timeout(Duration.ofSeconds(20))
                    .header("accept", "application/json")
                    .header("api-key", apiKey)
                    .header("content-type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            if (response.statusCode() >= 200
                    && response.statusCode() < 300) {

                logger.info(
                        "Brevo email accepted for recipient: {}",
                        recipientEmail
                );

            } else {
                logger.error(
                        "Brevo email failed. HTTP status: {}. Response: {}",
                        response.statusCode(),
                        response.body()
                );
            }

        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            logger.error("Brevo email sending was interrupted.");

        } catch (IOException | RuntimeException exception) {
            logger.error(
                    "Unable to send email through Brevo: {}",
                    exception.getMessage()
            );
        }
    }

    private String escapeJson(String value) {

        if (value == null) {
            return "";
        }

        StringBuilder escaped = new StringBuilder();

        for (char character : value.toCharArray()) {
            switch (character) {
                case '"' -> escaped.append("\\\"");
                case '\\' -> escaped.append("\\\\");
                case '\b' -> escaped.append("\\b");
                case '\f' -> escaped.append("\\f");
                case '\n' -> escaped.append("\\n");
                case '\r' -> escaped.append("\\r");
                case '\t' -> escaped.append("\\t");
                default -> {
                    if (character < 0x20) {
                        escaped.append(String.format("\\u%04x", (int) character));
                    } else {
                        escaped.append(character);
                    }
                }
            }
        }

        return escaped.toString();
    }
}
