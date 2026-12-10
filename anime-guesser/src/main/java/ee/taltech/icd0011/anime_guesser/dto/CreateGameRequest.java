package ee.taltech.icd0011.anime_guesser.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Parameters for creating a game lobby")
public record CreateGameRequest(
        @Schema(description = "Maximum number of players allowed in the game", example = "8", minimum = "1")
        @NotNull
        @Positive
        Integer maxPlayers,
        @Schema(description = "Anime IDs to include as rounds in the game", example = "[1, 2, 3]")
        @NotEmpty
        List<Long> animeIds

) {



}
