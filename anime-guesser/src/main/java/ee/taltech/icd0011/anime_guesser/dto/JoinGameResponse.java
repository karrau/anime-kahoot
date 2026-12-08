package ee.taltech.icd0011.anime_guesser.dto;

import ee.taltech.icd0011.anime_guesser.constants.GameState;

public record JoinGameResponse(
        Long gameId,
        String gameCode,
        GameState state
) {
}
