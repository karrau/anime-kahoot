package ee.taltech.icd0011.anime_guesser.repository;

import ee.taltech.icd0011.anime_guesser.model.GamePlayer;
import org.springframework.data.repository.CrudRepository;

import java.util.List;
import java.util.Optional;

public interface GamePlayerRepository extends CrudRepository<GamePlayer, Long> {

    long countByGameId(Long gameId);

    boolean existsByGameIdAndUserId(Long gameId, Long userId);

    Optional<GamePlayer> findByGameIdAndUserId(Long gameId, Long userId);

    List<GamePlayer> findByGameIdOrderByScoreDesc(Long gameId);
}
