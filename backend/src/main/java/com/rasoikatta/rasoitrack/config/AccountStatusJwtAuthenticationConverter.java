
package com.rasoikatta.rasoitrack.config;

import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.repository.UserRepository;

import java.util.Collection;
import java.util.List;
import java.util.Locale;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.stereotype.Component;

@Component
public class AccountStatusJwtAuthenticationConverter
        implements Converter<Jwt, AbstractAuthenticationToken> {

    private final UserRepository userRepository;
    private final JwtAuthenticationConverter jwtAuthenticationConverter;

    public AccountStatusJwtAuthenticationConverter(UserRepository userRepository) {
        this.userRepository = userRepository;

        this.jwtAuthenticationConverter = new JwtAuthenticationConverter();

        this.jwtAuthenticationConverter.setJwtGrantedAuthoritiesConverter(
                this::convertRoleToAuthority
        );
    }

    private Collection<GrantedAuthority> convertRoleToAuthority(Jwt jwt) {

        String role = jwt.getClaimAsString("role");

        if (role == null || role.isBlank()) {
            throw new BadCredentialsException("User role is missing.");
        }

        return List.of(
                new SimpleGrantedAuthority(
                        "ROLE_" + role.toUpperCase(Locale.ROOT)
                )
        );
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {

        Object userIdValue = jwt.getClaim("userId");
        Object tokenVersionValue = jwt.getClaim("tokenVersion");
        String tokenRole = jwt.getClaimAsString("role");

        if (!(userIdValue instanceof Number)
                || !(tokenVersionValue instanceof Number)
                || tokenRole == null) {
            throw new BadCredentialsException("Invalid authentication token.");
        }

        Long userId = ((Number) userIdValue).longValue();
        Long tokenVersion = ((Number) tokenVersionValue).longValue();

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new BadCredentialsException("User account not found."));

        if (user.getAccountStatus() != User.AccountStatus.ACTIVE) {
            throw new BadCredentialsException("User account is inactive.");
        }

        if (user.getTokenVersion() == null
                || user.getTokenVersion().longValue() != tokenVersion) {
            throw new BadCredentialsException(
                    "Session has expired. Please log in again."
            );
        }

        if (!user.getRole().name().equals(tokenRole)) {
            throw new BadCredentialsException("Invalid user role.");
        }

        return jwtAuthenticationConverter.convert(jwt);
    }
}
