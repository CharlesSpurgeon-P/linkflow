package com.linkflow.security;

import com.linkflow.support.TestFixtures;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private final JwtService jwtService = new JwtService(TestFixtures.properties());
    private final AuthenticatedUser user = new AuthenticatedUser(42L, "charles@example.com");

    @Test
    void generatedTokenRoundTrips() {
        String token = jwtService.generateToken(user);

        assertThat(jwtService.parseToken(token)).contains(user);
    }

    @Test
    void tamperedTokenIsRejected() {
        String token = jwtService.generateToken(user);
        String tampered = token.substring(0, token.length() - 2) + (token.endsWith("A") ? "BB" : "AA");

        assertThat(jwtService.parseToken(tampered)).isEmpty();
    }

    @Test
    void expiredTokenIsRejected() {
        JwtService shortLived = new JwtService(TestFixtures.properties(Duration.ofSeconds(-5)));

        assertThat(shortLived.parseToken(shortLived.generateToken(user))).isEmpty();
    }

    @Test
    void garbageTokenIsRejected() {
        assertThat(jwtService.parseToken("not-a-jwt")).isEmpty();
    }
}
