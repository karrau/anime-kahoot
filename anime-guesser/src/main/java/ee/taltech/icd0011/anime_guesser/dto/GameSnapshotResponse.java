package ee.taltech.icd0011.anime_guesser.dto;

import ee.taltech.icd0011.anime_guesser.constants.GameState;

import java.time.LocalDateTime;

public record GameSnapshotResponse(
        Long gameId,
        String gameCode,
        GameState state,
        Long hostUserId,
        Integer maxPlayers,
        Long joinedPlayers,
        Integer totalRounds,
        Integer currentRoundNumber,
        Boolean hasActiveRound,
        LocalDateTime createdAt,
        LocalDateTime startedAt,
        LocalDateTime finishedAt
) {
}
