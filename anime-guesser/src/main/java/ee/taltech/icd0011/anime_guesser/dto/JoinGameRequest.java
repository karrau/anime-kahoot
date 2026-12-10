package ee.taltech.icd0011.anime_guesser.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Game lobby code used to join a game")
public record JoinGameRequest(
        @Schema(description = "Four digit code displayed by the game host", example = "4821", pattern = "^\\d{4}$")
        @NotBlank
        @Pattern(regexp = "^\\d{4}$")
        String gameCode
) {
}
