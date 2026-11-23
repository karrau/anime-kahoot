package ee.taltech.icd0011.anime_guesser.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.List;

public record CreateGameRequest(
        @NotNull
        @Positive
        Integer maxPlayers,
        @NotEmpty
        List<Long> animeIds

) {



}
