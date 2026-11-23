package ee.taltech.icd0011.anime_guesser.dto;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record StartGameRequest(
        @NotEmpty
        List<Long> animeIds
) {
}
