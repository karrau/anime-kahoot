package ee.taltech.icd0011.anime_guesser.dto;

import ee.taltech.icd0011.anime_guesser.constants.RoundStatus;

import java.time.LocalDateTime;

public record CurrentRoundResponse(
        Long roundId,
        Integer roundNumber,
        RoundStatus status,
        Integer points,
        Integer durationSec,
        LocalDateTime startedAt,
        LocalDateTime endedAt,
        LocalDateTime endsAt,
        Long animeId,
        Long openingVideoId,
        String openingUrl,
        Boolean answerSubmitted
) {
}
