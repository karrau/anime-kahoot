package ee.taltech.icd0011.anime_guesser.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Whether a participant has answered the active round")
public record PlayerRoundAnswerStatusResponse(
        @Schema(description = "Participant user ID", example = "7") Long userId,
        @Schema(description = "Whether this participant has submitted an answer", example = "true") Boolean answered
) {
}
