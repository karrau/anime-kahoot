package ee.taltech.icd0011.anime_guesser.dto;

import ee.taltech.icd0011.anime_guesser.constants.RoundStatus;

import java.time.LocalDateTime;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Current round information visible to a participant")
public record CurrentRoundResponse(
        @Schema(description = "Round ID", example = "12")
        Long roundId,
        @Schema(description = "Round number, starting at one", example = "2")
        Integer roundNumber,
        @Schema(description = "Round lifecycle state", example = "ACTIVE")
        RoundStatus status,
        @Schema(description = "Maximum points for a correct answer", example = "100")
        Integer points,
        @Schema(description = "Scheduled round deadline")
        LocalDateTime endsAt,
        @Schema(description = "Opening video URL")
        String openingUrl,
        @Schema(description = "Whether the current player has submitted an answer", example = "false")
        Boolean answerSubmitted
) {
}
