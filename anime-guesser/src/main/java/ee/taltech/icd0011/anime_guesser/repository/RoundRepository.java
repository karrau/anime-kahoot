package ee.taltech.icd0011.anime_guesser.repository;

import ee.taltech.icd0011.anime_guesser.model.Round;
import ee.taltech.icd0011.anime_guesser.constants.RoundStatus;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface RoundRepository extends CrudRepository<Round, Long> {
    List<Round> findByGameIdOrderByRoundNumberAsc(Long gameId);

    Optional<Round> findByGameIdAndStatus(Long gameId, RoundStatus status);

    @Modifying
    @Query("""
    UPDATE round
    SET status = 'CLOSED',
        ended_at = :endedAt
    WHERE id = :roundId
      AND status = 'ACTIVE'
    """)
    int closeRoundIfActive(@Param("roundId") Long roundId,
                           @Param("endedAt") LocalDateTime endedAt);

    @Query("""
    SELECT *
    FROM round
    WHERE game_id = :gameId
      AND status = 'PENDING'
    ORDER BY round_number ASC
    LIMIT 1
    """)
    Optional<Round> findFirstPendingRound(@Param("gameId") Long gameId);

    @Modifying
    @Query("""
    UPDATE round
    SET status = 'ACTIVE',
        started_at = :startedAt,
        ended_at = NULL
    WHERE id = :roundId
      AND status = 'PENDING'
    """)
    int activatePendingRound(@Param("roundId") Long roundId,
                             @Param("startedAt") LocalDateTime startedAt);

    /** make_interval because you cant add integer to datetime so you add an inteval of 00:00:30 **/
    @Query("""
    SELECT *
    FROM round
    WHERE status = 'ACTIVE'
      AND started_at IS NOT NULL
      AND (started_at + make_interval(secs => duration_sec)) <= :now
    """)
    List<Round> findExpiredActiveRounds(@Param("now") LocalDateTime now);
}
