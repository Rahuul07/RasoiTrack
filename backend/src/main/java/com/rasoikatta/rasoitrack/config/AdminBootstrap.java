
package com.rasoikatta.rasoitrack.config;

import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.repository.UserRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger logger =
            LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

@Value("${app.bootstrap.admin.name:}")
private String adminName;

@Value("${app.bootstrap.admin.email:}")
private String adminEmail;

@Value("${app.bootstrap.admin.password:}")
private String adminPassword;

    public AdminBootstrap(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {

        // Never create another Admin if one already exists.
        if (userRepository.existsByRole(User.Role.ADMIN)) {
            logger.info("Admin account already exists. Skipping bootstrap.");
            return;
        }

        // Do not create an account without configured credentials.
        if (adminName.isBlank()
                || adminEmail.isBlank()
                || adminPassword.isBlank()) {
            logger.warn(
                "Initial Admin not created. Configure ADMIN_NAME, ADMIN_EMAIL and ADMIN_PASSWORD."
            );
            return;
        }

        String normalizedEmail = adminEmail.trim().toLowerCase();

        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new IllegalStateException(
                "The configured Admin email already belongs to another account."
            );
        }

        User admin = new User();
        admin.setFullName(adminName.trim());
        admin.setEmail(normalizedEmail);
        admin.setPasswordHash(passwordEncoder.encode(adminPassword));
        admin.setRole(User.Role.ADMIN);
        admin.setAccountStatus(User.AccountStatus.ACTIVE);

        userRepository.save(admin);

        logger.info("Initial Admin account created successfully.");
    }
}
