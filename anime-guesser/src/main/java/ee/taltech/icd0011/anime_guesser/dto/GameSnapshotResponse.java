package ee.taltech.icd0011.anime_guesser.dto;

import ee.taltech.icd0011.anime_guesser.constants.GameState;

import java.time.LocalDateTime;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Game state and progress summary")
public record GameSnapshotResponse(
        @Schema(description = "Four digit lobby code", example = "4821")
        String gameCode,
        @Schema(description = "Current game state", example = "IN_PROGRESS")
        GameState state,
        @Schema(description = "Maximum number of players", example = "8")
        Integer maxPlayers,
        @Schema(description = "Number of players who joined", example = "4")
        Long joinedPlayers
) {
}
