package ee.taltech.icd0011.anime_guesser.dto;

import ee.taltech.icd0011.anime_guesser.constants.GameState;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Game details after joining a lobby")
public record JoinGameResponse(
        @Schema(description = "Game ID", example = "27")
        Long gameId,
        @Schema(description = "Four digit lobby code", example = "4821")
        String gameCode,
        @Schema(description = "Current game state", example = "LOBBY")
        GameState state
) {
}
