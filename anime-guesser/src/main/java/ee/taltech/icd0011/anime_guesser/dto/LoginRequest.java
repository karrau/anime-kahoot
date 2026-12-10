package ee.taltech.icd0011.anime_guesser.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Credentials used to obtain a JWT access token")
public record LoginRequest(
        @Schema(description = "Registered username", example = "animefan")
        String username,
        @Schema(description = "Account password", example = "safePassword", format = "password")
        String password
) {
}
