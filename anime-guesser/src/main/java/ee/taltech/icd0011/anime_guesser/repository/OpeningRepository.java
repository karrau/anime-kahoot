package ee.taltech.icd0011.anime_guesser.repository;

import ee.taltech.icd0011.anime_guesser.model.Opening;
import org.springframework.data.repository.CrudRepository;

import java.util.List;
import java.util.Optional;

public interface OpeningRepository extends CrudRepository<Opening, Long> {
    List<Opening> findByAnimeIdIn(List<Long> animeIds);

    Optional<Opening> findByAnimeId(Long animeId);
}
