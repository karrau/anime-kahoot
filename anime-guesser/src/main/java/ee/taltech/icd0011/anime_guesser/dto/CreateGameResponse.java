package ee.taltech.icd0011.anime_guesser.dto;

import ee.taltech.icd0011.anime_guesser.constants.GameState;

import java.util.Set;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Created game lobby details")
public record CreateGameResponse(
        @Schema(description = "New game ID", example = "27")
        Long gameId,
        @Schema(description = "Maximum number of players", example = "8")
        Integer maxPlayers,
        @Schema(description = "Number of rounds in the game", example = "5")
        Integer roundCount,
        @Schema(description = "Four digit code players use to join", example = "4821")
        String gameCode,
        @Schema(description = "Initial game state", example = "LOBBY")
        GameState state


) {

}
