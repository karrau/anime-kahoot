package ee.taltech.icd0011.anime_guesser.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Answer submitted for the active round")
public record SubmitAnswerRequest(
        @Schema(description = "Anime title guessed by the player", example = "Fullmetal Alchemist: Brotherhood", maxLength = 255)
        @NotBlank
        @Size(max = 255)
        String answerText
) {
}
