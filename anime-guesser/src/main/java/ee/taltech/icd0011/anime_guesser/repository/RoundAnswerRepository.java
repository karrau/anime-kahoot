package ee.taltech.icd0011.anime_guesser.repository;

import ee.taltech.icd0011.anime_guesser.model.RoundAnswer;
import org.springframework.data.repository.CrudRepository;

public interface RoundAnswerRepository extends CrudRepository<RoundAnswer, Long> {
    boolean existsByRoundIdAndUserId(Long roundId, Long userId);

    long countByRoundId(Long roundId);
}
