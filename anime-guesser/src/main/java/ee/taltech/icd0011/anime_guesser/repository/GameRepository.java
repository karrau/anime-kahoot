package ee.taltech.icd0011.anime_guesser.repository;

import ee.taltech.icd0011.anime_guesser.model.Game;
import org.springframework.data.repository.CrudRepository;

import java.util.Optional;

public interface GameRepository extends CrudRepository<Game,Long> {
    boolean existsByGameCode(String gameCode);

    Optional<Game> findByGameCode(String gameCode);
}
