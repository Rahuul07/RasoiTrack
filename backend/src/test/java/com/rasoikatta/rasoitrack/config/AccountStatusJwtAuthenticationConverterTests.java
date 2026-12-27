package com.rasoikatta.rasoitrack.config;

import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.repository.UserRepository;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccountStatusJwtAuthenticationConverterTests {

    @Mock
    private UserRepository userRepository;

    private AccountStatusJwtAuthenticationConverter converter;

    @BeforeEach
    void setUp() {
        converter = new AccountStatusJwtAuthenticationConverter(userRepository);
    }

    private User createActiveCustomer() {

        User user = new User();

        user.setUserId(10L);
        user.setFullName("Test Customer");
        user.setEmail("testcustomer@example.com");
        user.setPasswordHash("test-password-hash");
        user.setRole(User.Role.CUSTOMER);
        user.setAccountStatus(User.AccountStatus.ACTIVE);
        user.setTokenVersion(0);

        return user;
    }

    private Jwt createJwt(Long userId, Long tokenVersion, String role) {

        return Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .subject("test-user")
                .claim("userId", userId)
                .claim("tokenVersion", tokenVersion)
                .claim("role", role)
                .build();
    }

    @Test
    void activeUserWithValidTokenShouldAuthenticateSuccessfully() {

        User user = createActiveCustomer();

        when(userRepository.findById(10L))
                .thenReturn(Optional.of(user));

        Jwt jwt = createJwt(10L, 0L, "CUSTOMER");

        Authentication authentication = converter.convert(jwt);

        assertNotNull(authentication);
        assertTrue(authentication.isAuthenticated());
        assertTrue(authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority().equals("ROLE_CUSTOMER")));

        verify(userRepository).findById(10L);
    }

    @Test
    void missingUserIdShouldRejectToken() {

        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .subject("test-user")
                .claim("tokenVersion", 0L)
                .claim("role", "CUSTOMER")
                .build();

        BadCredentialsException exception = assertThrows(
                BadCredentialsException.class,
                () -> converter.convert(jwt)
        );

        assertEquals("Invalid authentication token.", exception.getMessage());

        verifyNoInteractions(userRepository);
    }

    @Test
    void missingTokenVersionShouldRejectToken() {

        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .subject("test-user")
                .claim("userId", 10L)
                .claim("role", "CUSTOMER")
                .build();

        BadCredentialsException exception = assertThrows(
                BadCredentialsException.class,
                () -> converter.convert(jwt)
        );

        assertEquals("Invalid authentication token.", exception.getMessage());

        verifyNoInteractions(userRepository);
    }

    @Test
    void missingRoleShouldRejectToken() {

        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .subject("test-user")
                .claim("userId", 10L)
                .claim("tokenVersion", 0L)
                .build();

        BadCredentialsException exception = assertThrows(
                BadCredentialsException.class,
                () -> converter.convert(jwt)
        );

        assertEquals("Invalid authentication token.", exception.getMessage());

        verifyNoInteractions(userRepository);
    }

    @Test
    void nonexistentUserShouldRejectToken() {

        when(userRepository.findById(10L))
                .thenReturn(Optional.empty());

        Jwt jwt = createJwt(10L, 0L, "CUSTOMER");

        BadCredentialsException exception = assertThrows(
                BadCredentialsException.class,
                () -> converter.convert(jwt)
        );

        assertEquals("User account not found.", exception.getMessage());

        verify(userRepository).findById(10L);
    }

    @Test
    void inactiveUserShouldRejectToken() {

        User user = createActiveCustomer();
        user.setAccountStatus(User.AccountStatus.INACTIVE);

        when(userRepository.findById(10L))
                .thenReturn(Optional.of(user));

        Jwt jwt = createJwt(10L, 0L, "CUSTOMER");

        BadCredentialsException exception = assertThrows(
                BadCredentialsException.class,
                () -> converter.convert(jwt)
        );

        assertEquals("User account is inactive.", exception.getMessage());

        verify(userRepository).findById(10L);
    }

    @Test
    void mismatchedTokenVersionShouldRejectToken() {

        User user = createActiveCustomer();
        user.setTokenVersion(2);

        when(userRepository.findById(10L))
                .thenReturn(Optional.of(user));

        Jwt jwt = createJwt(10L, 1L, "CUSTOMER");

        BadCredentialsException exception = assertThrows(
                BadCredentialsException.class,
                () -> converter.convert(jwt)
        );

        assertEquals(
                "Session has expired. Please log in again.",
                exception.getMessage()
        );

        verify(userRepository).findById(10L);
    }

    @Test
    void mismatchedRoleShouldRejectToken() {

        User user = createActiveCustomer();

        when(userRepository.findById(10L))
                .thenReturn(Optional.of(user));

        Jwt jwt = createJwt(10L, 0L, "OWNER");

        BadCredentialsException exception = assertThrows(
                BadCredentialsException.class,
                () -> converter.convert(jwt)
        );

        assertEquals("Invalid user role.", exception.getMessage());

        verify(userRepository).findById(10L);
    }
}