package ee.taltech.icd0011.anime_guesser.repository;

import ee.taltech.icd0011.anime_guesser.model.Game;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface GameRepository extends CrudRepository<Game,Long> {
    boolean existsByGameCode(String gameCode);

    Optional<Game> findByGameCode(String gameCode);

    /** @Modifying here to update rows and to check rowcount of changed rows**/
    @Modifying
    @Query("""
    UPDATE game
    SET game_state = 'FINISHED',
        finished_at = :finishedAt
    WHERE id = :gameId
      AND game_state = 'IN_PROGRESS'
    """)
    int finishGameIfInProgress(@Param("gameId") Long gameId,
                               @Param("finishedAt") LocalDateTime finishedAt);
}
