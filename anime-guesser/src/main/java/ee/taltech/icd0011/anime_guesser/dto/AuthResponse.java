package ee.taltech.icd0011.anime_guesser.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Authentication token response")
public record AuthResponse (
        @Schema(description = "JWT bearer access token", example = "eyJhbGciOiJIUzI1NiJ9...")
        String token
) {
}
