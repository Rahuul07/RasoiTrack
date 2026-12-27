
package com.rasoikatta.rasoitrack.config;

import java.util.Base64;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import static org.junit.jupiter.api.Assertions.*;

class SecurityConfigTests {

    private SecurityConfig securityConfig;

    @BeforeEach
    void setUp() {
        securityConfig = new SecurityConfig();
    }

    private String testSecret() {
        return Base64.getEncoder().encodeToString(
                "rasoitrack-test-secret-key-32-bytes".getBytes()
        );
    }

    @Test
    void passwordEncoderShouldHashAndVerifyPassword() {

        PasswordEncoder encoder = securityConfig.passwordEncoder();

        String rawPassword = "TestPassword@123";
        String encodedPassword = encoder.encode(rawPassword);

        assertNotNull(encodedPassword);
        assertNotEquals(rawPassword, encodedPassword);
        assertTrue(encoder.matches(rawPassword, encodedPassword));
        assertFalse(encoder.matches("WrongPassword@123", encodedPassword));
    }

    @Test
    void jwtEncoderAndDecoderShouldWorkTogether() {

        String secret = testSecret();

        JwtEncoder encoder = securityConfig.jwtEncoder(secret);
        JwtDecoder decoder = securityConfig.jwtDecoder(secret);

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject("test-user")
                .claim("userId", 10L)
                .claim("tokenVersion", 0L)
                .claim("role", "CUSTOMER")
                .build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();

        String token = encoder.encode(
                JwtEncoderParameters.from(header, claims)
        ).getTokenValue();

        Jwt decodedJwt = decoder.decode(token);

        assertNotNull(token);
        assertEquals("test-user", decodedJwt.getSubject());
        assertEquals(10L, ((Number) decodedJwt.getClaim("userId")).longValue());
        assertEquals(0L, ((Number) decodedJwt.getClaim("tokenVersion")).longValue());
        assertEquals("CUSTOMER", decodedJwt.getClaimAsString("role"));
    }

    @Test
    void corsConfigurationShouldAllowConfiguredFrontendOrigin() {

        CorsConfigurationSource source =
                securityConfig.corsConfigurationSource(
                        "http://localhost:5173"
                );

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/owner/dashboard");

        CorsConfiguration configuration =
                source.getCorsConfiguration(request);

        assertNotNull(configuration);
        assertTrue(configuration.getAllowedOrigins()
                .contains("http://localhost:5173"));
        assertTrue(configuration.getAllowedMethods()
                .contains("POST"));
        assertTrue(configuration.getAllowedMethods()
                .contains("OPTIONS"));
        assertTrue(configuration.getAllowedHeaders()
                .contains("Authorization"));
        assertTrue(configuration.getAllowedHeaders()
                .contains("Content-Type"));
        assertTrue(configuration.getAllowCredentials());
    }

    @Test
    void corsConfigurationShouldParseMultipleOrigins() {

        CorsConfigurationSource source =
                securityConfig.corsConfigurationSource(
                        "http://localhost:5173, https://rasoikatta.example.com"
                );

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/health");

        CorsConfiguration configuration =
                source.getCorsConfiguration(request);

        assertNotNull(configuration);
        assertEquals(
                List.of(
                        "http://localhost:5173",
                        "https://rasoikatta.example.com"
                ),
                configuration.getAllowedOrigins()
        );
    }
}
