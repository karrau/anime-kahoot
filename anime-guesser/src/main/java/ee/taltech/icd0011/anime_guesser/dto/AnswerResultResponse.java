package ee.taltech.icd0011.anime_guesser.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Result of evaluating a player's answer")
public record AnswerResultResponse(
        @Schema(description = "ID of the round answered", example = "12")
        Long roundId,
        @Schema(description = "Whether the answer matched the anime title", example = "true")
        Boolean correct,
        @Schema(description = "Points awarded for this answer", example = "100")
        Integer awardedPoints
) {
}
