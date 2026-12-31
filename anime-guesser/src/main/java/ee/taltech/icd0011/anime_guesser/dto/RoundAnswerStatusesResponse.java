package ee.taltech.icd0011.anime_guesser.dto;

import ee.taltech.icd0011.anime_guesser.model.Round;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Answer status for every participant in the active or most recently closed round")
public record RoundAnswerStatusesResponse(
        @Schema(description = "The active round, or the most recently closed round if no round is active")
        Round activeRound,
        @Schema(description = "One answer status per participant, ordered by score descending")
        List<PlayerRoundAnswerStatusResponse> statuses
) {
}
