package ee.taltech.icd0011.anime_guesser.controller;

import ee.taltech.icd0011.anime_guesser.model.Anime;
import ee.taltech.icd0011.anime_guesser.repository.AnimeRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/anime")
public class AnimeController {

    private final AnimeRepository animeRepository;

    public AnimeController(AnimeRepository animeRepository) {
        this.animeRepository = animeRepository;
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        return ((List<Anime>) animeRepository.findAll()).stream()
                .map(a -> Map.<String, Object>of("id", a.getId(), "name", a.getAnimeName()))
                .toList();
    }
}
