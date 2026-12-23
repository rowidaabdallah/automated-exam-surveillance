package com.invigi.security;

import com.invigi.model.Role;
import com.invigi.model.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET = "invigi-test-secret-key-with-at-least-32-bytes-2026";

    private User user() {
        User user = new User();
        user.setId(7L);
        user.setFullName("Sara Ahmed");
        user.setEmail("proctor@invigi.com");
        user.setRole(Role.PROCTOR);
        return user;
    }

    @Test
    @DisplayName("a generated token carries the email, the user id and the role")
    void tokenCarriesClaims() {
        JwtService service = new JwtService(SECRET, 480);

        String token = service.generateToken(user());
        Claims claims = Jwts.parser()
                .verifyWith(io.jsonwebtoken.security.Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .build()
                .parseSignedClaims(token)
                .getPayload();

        assertThat(claims.getSubject()).isEqualTo("proctor@invigi.com");
        assertThat(claims.get("role", String.class)).isEqualTo("PROCTOR");
        assertThat(claims.get("uid", Integer.class)).isEqualTo(7);
        assertThat(claims.getExpiration()).isAfter(claims.getIssuedAt());
    }

    @Test
    @DisplayName("extractEmail returns the subject of a valid token")
    void extractEmailRoundTrip() {
        JwtService service = new JwtService(SECRET, 480);

        assertThat(service.extractEmail(service.generateToken(user()))).isEqualTo("proctor@invigi.com");
        assertThat(service.getExpirationMinutes()).isEqualTo(480L);
    }

    @Test
    @DisplayName("a token signed with another key is rejected")
    void rejectsForeignSignature() {
        JwtService issuer = new JwtService(SECRET, 480);
        JwtService other = new JwtService("another-secret-key-that-is-long-enough-for-hs512-signing-2026-xyz", 480);

        assertThatThrownBy(() -> other.extractEmail(issuer.generateToken(user())))
                .isInstanceOf(io.jsonwebtoken.security.SignatureException.class);
    }
}
