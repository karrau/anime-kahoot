package ee.taltech.icd0011.anime_guesser.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubmitAnswerRequest(
        @NotBlank
        @Size(max = 255)
        String answerText
) {
}
