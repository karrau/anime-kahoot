package ee.taltech.icd0011.anime_guesser.repository;

import ee.taltech.icd0011.anime_guesser.model.GamePlayer;
import org.springframework.data.repository.CrudRepository;

import java.util.List;
import java.util.Optional;

public interface GamePlayerRepository extends CrudRepository<GamePlayer, Long> {

    //how many players are in the game
    long countByGameId(Long gameId);


    //used to check if player has already joined the game
    boolean existsByGameIdAndUserId(Long gameId, Long userId);

    Optional<GamePlayer> findByGameIdAndUserId(Long gameId, Long userId);

    List<GamePlayer> findByGameIdOrderByScoreDesc(Long gameId);
}
