package ee.taltech.icd0011.anime_guesser.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTokenServiceTest {

    private final JwtTokenService jwtTokenService = new JwtTokenService("this-is-a-32-byte-dev-secret-key");

    @Test
    void createToken_preservesUsernameAndRoles() {
        String token = jwtTokenService.createToken("sakura", List.of("ROLE_USER"));

        assertThat(jwtTokenService.parseToken(token).getSubject()).isEqualTo("sakura");
        assertThat(jwtTokenService.parseToken(token).get("roles", List.class)).containsExactly("ROLE_USER");
        assertThat(jwtTokenService.parseToken(token).getExpiration()).isAfter(jwtTokenService.parseToken(token).getIssuedAt());
    }

    @Test
    void parseToken_rejectsTokenSignedByAnotherSecret() {
        String token = new JwtTokenService("another-32-byte-dev-secret-key-123").createToken("sakura", List.of());

        assertThatThrownBy(() -> jwtTokenService.parseToken(token)).isInstanceOf(RuntimeException.class);
    }
}
