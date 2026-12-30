package ee.taltech.icd0011.anime_guesser.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "One player's leaderboard entry")
public record LeaderboardEntryResponse(
        @Schema(description = "Player username", example = "animeFan")
        String username,
        @Schema(description = "Player's total score", example = "300")
        Integer score
) {
}
