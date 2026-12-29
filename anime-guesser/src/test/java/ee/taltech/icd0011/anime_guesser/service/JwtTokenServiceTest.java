package ee.taltech.icd0011.anime_guesser.service;

import ee.taltech.icd0011.anime_guesser.config.JwtConfig;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTokenServiceTest {

    private final JwtTokenService jwtTokenService = new JwtTokenService("this-is-a-32-byte-dev-secret-key");
    private final JwtDecoder jwtDecoder = new JwtConfig().jwtDecoder("this-is-a-32-byte-dev-secret-key");

    @Test
    void createToken_preservesUsernameAndRoles() {
        // Arrange
        String token = jwtTokenService.createToken("sakura", List.of("ROLE_USER"));

        // Act
        Jwt jwt = jwtDecoder.decode(token);

        // Assert
        assertThat(jwt.getSubject()).isEqualTo("sakura");
        assertThat(jwt.getClaimAsStringList("roles")).containsExactly("ROLE_USER");
        assertThat(jwt.getExpiresAt()).isAfter(jwt.getIssuedAt());
    }

    @Test
    void parseToken_rejectsTokenSignedByAnotherSecret() {
        // Arrange
        String token = new JwtTokenService("another-32-byte-dev-secret-key-123").createToken("sakura", List.of());

        // Act and assert
        assertThatThrownBy(() -> jwtDecoder.decode(token)).isInstanceOf(RuntimeException.class);
    }
}
