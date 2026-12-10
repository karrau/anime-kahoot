package ee.taltech.icd0011.anime_guesser.dto;

import ee.taltech.icd0011.anime_guesser.constants.GameState;

import java.time.LocalDateTime;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Game state and progress summary")
public record GameSnapshotResponse(
        @Schema(description = "Game ID", example = "27")
        Long gameId,
        @Schema(description = "Four digit lobby code", example = "4821")
        String gameCode,
        @Schema(description = "Current game state", example = "IN_PROGRESS")
        GameState state,
        @Schema(description = "User ID of the game host", example = "1")
        Long hostUserId,
        @Schema(description = "Maximum number of players", example = "8")
        Integer maxPlayers,
        @Schema(description = "Number of players who joined", example = "4")
        Long joinedPlayers,
        @Schema(description = "Total number of rounds", example = "5")
        Integer totalRounds,
        @Schema(description = "Current round number, if available", example = "2")
        Integer currentRoundNumber,
        @Schema(description = "Whether a round is currently active", example = "true")
        Boolean hasActiveRound,
        @Schema(description = "Game creation time")
        LocalDateTime createdAt,
        @Schema(description = "Game start time")
        LocalDateTime startedAt,
        @Schema(description = "Game finish time")
        LocalDateTime finishedAt
) {
}
