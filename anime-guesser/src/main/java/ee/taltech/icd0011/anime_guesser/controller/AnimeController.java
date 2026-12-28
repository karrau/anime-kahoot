package ee.taltech.icd0011.anime_guesser.controller;

import ee.taltech.icd0011.anime_guesser.model.Anime;
import ee.taltech.icd0011.anime_guesser.repository.AnimeRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/anime")
@Tag(name = "Anime", description = "Anime titles available in the game")
@SecurityRequirement(name = "bearerAuth")
public class AnimeController {

    private final AnimeRepository animeRepository;

    public AnimeController(AnimeRepository animeRepository) {
        this.animeRepository = animeRepository;
    }

    @GetMapping
    @Operation(summary = "List available anime", description = "Returns the anime IDs and names that can be selected for a game.")
    @ApiResponse(responseCode = "200", description = "Anime list returned")
    @ApiResponse(responseCode = "401", description = "Authentication is required")
    public List<Map<String, Object>> list() {
        List<Map<String, Object>> result = new ArrayList<>();

        for (Anime a : animeRepository.findAll()) {
            result.add(Map.of("id", a.getId(), "name", a.getAnimeName()));
        }

        return result;
    }
}
