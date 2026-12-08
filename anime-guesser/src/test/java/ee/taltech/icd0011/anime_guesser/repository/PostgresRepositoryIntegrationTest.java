package ee.taltech.icd0011.anime_guesser.repository;

import ee.taltech.icd0011.anime_guesser.constants.GameState;
import ee.taltech.icd0011.anime_guesser.constants.RoundStatus;
import ee.taltech.icd0011.anime_guesser.model.Anime;
import ee.taltech.icd0011.anime_guesser.model.Game;
import ee.taltech.icd0011.anime_guesser.model.GameAnime;
import ee.taltech.icd0011.anime_guesser.model.Round;
import ee.taltech.icd0011.anime_guesser.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDateTime;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "game.round.auto-close-interval-ms=3600000")
class PostgresRepositoryIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired private GameRepository gameRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private AnimeRepository animeRepository;
    @Autowired private OpeningRepository openingRepository;
    @Autowired private RoundRepository roundRepository;

    @Test
    void gameRepository_persistsGameAndItsSelectedAnime() {
        User host = userRepository.findByUsername("user").orElseThrow();
        Anime anime = animeRepository.findAll().iterator().next();
        Game game = new Game();
        game.setHostId(host.getId());
        game.setGameCode(uniqueGameCode());
        game.setGameState(GameState.IN_PROGRESS);
        game.setMaxPlayers(6);
        game.setCreatedAt(LocalDateTime.now());
        game.setStartedAt(LocalDateTime.now());
        game.setGameAnimeIds(Set.of(new GameAnime(anime.getId())));

        Game saved = gameRepository.save(game);
        Game loaded = gameRepository.findByGameCode(saved.getGameCode()).orElseThrow();

        assertThat(loaded.getId()).isEqualTo(saved.getId());
        assertThat(loaded.getGameState()).isEqualTo(GameState.IN_PROGRESS);
        assertThat(loaded.getGameAnimeIds()).extracting(GameAnime::getAnimeId).containsExactly(anime.getId());
    }

    @Test
    void roundRepository_findsExpiredActiveRoundsUsingPostgresIntervalQuery() {
        User host = userRepository.findByUsername("user").orElseThrow();
        Anime anime = animeRepository.findAll().iterator().next();
        Long openingId = openingRepository.findByAnimeIdIn(java.util.List.of(anime.getId())).getFirst().getId();
        Game game = new Game();
        game.setHostId(host.getId());
        game.setGameCode(uniqueGameCode());
        game.setGameState(GameState.IN_PROGRESS);
        game.setMaxPlayers(4);
        game.setCreatedAt(LocalDateTime.now());
        Game savedGame = gameRepository.save(game);

        Round expired = Round.builder()
                .gameId(savedGame.getId()).roundNumber(1).animeId(anime.getId()).openingId(openingId)
                .points(100).durationSec(30).status(RoundStatus.ACTIVE)
                .startedAt(LocalDateTime.now().minusMinutes(1)).build();
        Round savedRound = roundRepository.save(expired);

        assertThat(roundRepository.findExpiredActiveRounds(LocalDateTime.now()))
                .extracting(Round::getId).contains(savedRound.getId());
    }

    private String uniqueGameCode() {
        String code;
        do {
            code = String.format("%04d", (int) (Math.random() * 9000) + 1000);
        } while (gameRepository.existsByGameCode(code));
        return code;
    }
}
