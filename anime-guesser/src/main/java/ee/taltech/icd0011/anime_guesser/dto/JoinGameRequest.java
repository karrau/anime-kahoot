package ee.taltech.icd0011.anime_guesser.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record JoinGameRequest(
        @NotBlank
        @Pattern(regexp = "^\\d{4}$")
        String gameCode
) {
}
