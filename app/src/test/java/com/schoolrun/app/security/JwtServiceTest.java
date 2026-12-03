package com.schoolrun.app.security;

import com.schoolrun.app.enums.Role;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private final JwtService jwtService = new JwtService(
            "test-secret-key-for-unit-tests-at-least-32-chars",
            3600,
            604800
    );

    @Test
    void generateAndValidateAccessTokenWithMultipleRoles() {
        String token = jwtService.generateAccessToken(42L, "owner@schoolrun.lk", Set.of(Role.VAN_OWNER, Role.DRIVER));

        Optional<JwtService.TokenClaims> parsed = jwtService.parseAndValidate(token, "access");
        assertThat(parsed).isPresent();
        assertThat(parsed.get().userId()).isEqualTo(42L);
        assertThat(parsed.get().email()).isEqualTo("owner@schoolrun.lk");
        assertThat(parsed.get().roles()).containsExactlyInAnyOrder(Role.VAN_OWNER, Role.DRIVER);
    }

    @Test
    void rejectWrongTokenType() {
        String refresh = jwtService.generateRefreshToken(7L, "parent@schoolrun.lk", Set.of(Role.PASSENGER));
        assertThat(jwtService.parseAndValidate(refresh, "access")).isEmpty();
        assertThat(jwtService.parseAndValidate(refresh, "refresh")).isPresent();
    }

    @Test
    void rejectTamperedToken() {
        String token = jwtService.generateAccessToken(1L, "user@schoolrun.lk", Set.of(Role.PASSENGER));
        String tampered = token.substring(0, token.length() - 4) + "AAAA";
        assertThat(jwtService.parseAndValidate(tampered, "access")).isEmpty();
    }

    @Test
    void rejectRevokedTokenAfterLogout() {
        String token = jwtService.generateAccessToken(1L, "user@schoolrun.lk", Set.of(Role.PASSENGER));
        assertThat(jwtService.parseAndValidate(token, "access")).isPresent();

        jwtService.revokeToken(token);
        assertThat(jwtService.parseAndValidate(token, "access")).isEmpty();
    }
}
