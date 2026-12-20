package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.PasswordResetToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PasswordResetTokenRepository
        extends JpaRepository<PasswordResetToken, Long> {

    Optional<PasswordResetToken> findByTokenHashAndUsedFalse(
            String tokenHash
    );

    List<PasswordResetToken> findAllByUser_UserIdAndUsedFalse(
            Long userId
    );
}