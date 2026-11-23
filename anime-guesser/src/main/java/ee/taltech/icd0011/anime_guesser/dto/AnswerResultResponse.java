package ee.taltech.icd0011.anime_guesser.dto;

public record AnswerResultResponse(
        Long roundId,
        Boolean correct,
        Integer awardedPoints
) {
}
