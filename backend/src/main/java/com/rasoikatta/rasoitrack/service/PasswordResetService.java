package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.dto.ForgotPasswordRequest;
import com.rasoikatta.rasoitrack.dto.ResetPasswordRequest;
import com.rasoikatta.rasoitrack.entity.PasswordResetToken;
import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.event.EmailRequestedEvent;
import com.rasoikatta.rasoitrack.repository.PasswordResetTokenRepository;
import com.rasoikatta.rasoitrack.repository.UserRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;

@Service
public class PasswordResetService {

    private static final int TOKEN_BYTES = 32;
    private static final int EXPIRY_MINUTES = 15;

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher eventPublisher;
    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${app.frontend.url:http://localhost:5173}")
    private String frontendUrl;

    public PasswordResetService(
            UserRepository userRepository,
            PasswordResetTokenRepository tokenRepository,
            PasswordEncoder passwordEncoder,
            ApplicationEventPublisher eventPublisher) {

        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public void requestPasswordReset(ForgotPasswordRequest request) {

        String email = request.getEmail().trim().toLowerCase();

        // Same public response is returned whether the account exists or not.
        User user = userRepository.findByEmail(email).orElse(null);

        if (user == null
                || user.getAccountStatus() != User.AccountStatus.ACTIVE) {
            return;
        }

        // Invalidate any previous unused reset links.
        List<PasswordResetToken> previousTokens =
                tokenRepository.findAllByUser_UserIdAndUsedFalse(
                        user.getUserId());

        for (PasswordResetToken previous : previousTokens) {
            previous.setUsed(true);
        }

        tokenRepository.saveAll(previousTokens);

        byte[] randomBytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(randomBytes);

        String rawToken = HexFormat.of().formatHex(randomBytes);
        String tokenHash = hashToken(rawToken);

        PasswordResetToken resetToken = new PasswordResetToken();
        resetToken.setUser(user);
        resetToken.setTokenHash(tokenHash);
        resetToken.setExpiresAt(
                LocalDateTime.now().plusMinutes(EXPIRY_MINUTES));
        resetToken.setUsed(false);

        tokenRepository.save(resetToken);

        String baseUrl = frontendUrl.replaceAll("/+$", "");
        String resetLink = baseUrl + "/reset-password?token=" + rawToken;

        String emailContent =
                "Hello " + user.getFullName() + ",\n\n"
                + "We received a request to reset your RasoiTrack password.\n\n"
                + "Use the link below to create a new password:\n"
                + resetLink + "\n\n"
                + "This link expires in 15 minutes and can only be used once.\n\n"
                + "If you did not request a password reset, you can ignore this email. "
                + "Your existing password will remain unchanged.\n\n"
                + "Regards,\nRasoi Katta";

        eventPublisher.publishEvent(new EmailRequestedEvent(
                user.getEmail(),
                user.getFullName(),
                "Reset your RasoiTrack password",
                emailContent
        ));
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {

        String rawToken = request.getToken().trim();

        if (!rawToken.matches("^[a-fA-F0-9]{64}$")) {
            throw new IllegalArgumentException(
                    "Invalid or expired password reset link.");
        }

        String tokenHash = hashToken(rawToken);

        PasswordResetToken resetToken =
                tokenRepository.findByTokenHashAndUsedFalse(tokenHash)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Invalid or expired password reset link."));

        if (!resetToken.getExpiresAt().isAfter(LocalDateTime.now())) {
            resetToken.setUsed(true);
            tokenRepository.save(resetToken);

            throw new IllegalArgumentException(
                    "Invalid or expired password reset link.");
        }

        User user = resetToken.getUser();

        if (user.getAccountStatus() != User.AccountStatus.ACTIVE) {
            resetToken.setUsed(true);
            tokenRepository.save(resetToken);

            throw new IllegalArgumentException(
                    "This account is inactive. Please contact the administrator.");
        }

        user.setPasswordHash(
                passwordEncoder.encode(request.getPassword()));

        userRepository.save(user);

        // One-time use: mark this token and all previous unused tokens as used.
        List<PasswordResetToken> unusedTokens =
                tokenRepository.findAllByUser_UserIdAndUsedFalse(
                        user.getUserId());

        for (PasswordResetToken token : unusedTokens) {
            token.setUsed(true);
        }

        tokenRepository.saveAll(unusedTokens);
    }

    private String hashToken(String token) {

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    token.getBytes(StandardCharsets.UTF_8));

            return HexFormat.of().formatHex(hash);

        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Unable to process password reset token.",
                    exception);
        }
    }
}