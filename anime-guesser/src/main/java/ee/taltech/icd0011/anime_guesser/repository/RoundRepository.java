package ee.taltech.icd0011.anime_guesser.repository;

import ee.taltech.icd0011.anime_guesser.model.Round;
import ee.taltech.icd0011.anime_guesser.constants.RoundStatus;
import org.springframework.data.repository.CrudRepository;

import java.util.List;
import java.util.Optional;

public interface RoundRepository extends CrudRepository<Round, Long> {
    List<Round> findByGameIdOrderByRoundNumberAsc(Long gameId);

    Optional<Round> findByGameIdAndStatus(Long gameId, RoundStatus status);

    Optional<Round> findFirstByGameIdAndRoundNumberGreaterThanOrderByRoundNumberAsc(Long gameId, Integer roundNumber);
}
