package ee.taltech.icd0011.anime_guesser.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Whether a participant has answered the active round")
public record PlayerRoundAnswerStatusResponse(
        @Schema(description = "Participant username", example = "animeFan") String username,
        @Schema(description = "Whether this participant has submitted an answer", example = "true") Boolean answered
) {
}
