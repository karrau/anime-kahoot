package ee.taltech.icd0011.anime_guesser.repository;

import ee.taltech.icd0011.anime_guesser.model.Round;
import ee.taltech.icd0011.anime_guesser.constants.RoundStatus;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RoundRepository extends CrudRepository<Round, Long> {
    List<Round> findByGameIdOrderByRoundNumberAsc(Long gameId);

    Optional<Round> findByGameIdAndStatus(Long gameId, RoundStatus status);

    @Query("""
    SELECT *
    FROM round
    WHERE game_id = :gameId
      AND round_number > :roundNumber
    ORDER BY round_number ASC
    LIMIT 1
    """)
    Optional<Round> findNextRound(@Param("gameId") Long gameId,
                                  @Param("roundNumber") Integer roundNumber);
}
