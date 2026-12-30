package ee.taltech.icd0011.anime_guesser.dto;

import ee.taltech.icd0011.anime_guesser.model.Round;

import java.util.List;

public record RoundAnswerStatusesResponse(Round activeRound, List<PlayerRoundAnswerStatusResponse> statuses) {
}
