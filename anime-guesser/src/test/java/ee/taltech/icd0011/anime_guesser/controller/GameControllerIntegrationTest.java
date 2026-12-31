package ee.taltech.icd0011.anime_guesser.controller;

import com.jayway.jsonpath.JsonPath;
import ee.taltech.icd0011.anime_guesser.model.Anime;
import ee.taltech.icd0011.anime_guesser.repository.AnimeRepository;
import ee.taltech.icd0011.anime_guesser.repository.GameRepository;
import ee.taltech.icd0011.anime_guesser.repository.RoundRepository;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Endpoint integration tests: real controller, services, repositories, and database. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Testcontainers
class GameControllerIntegrationTest {

    @Container
    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private AnimeRepository animeRepository;
    @Autowired private GameRepository gameRepository;
    @Autowired private RoundRepository roundRepository;

    @Test
    void createGame_persistsGameAndReturnsCreatedResponse() throws Exception {
        String host = registerUser();
        List<Long> animeIds = animeIds(2);

        String response = mockMvc.perform(post("/api/v1/game/create").principal(authentication(host))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createGameJson(6, animeIds)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.gameId").isNumber())
                .andExpect(jsonPath("$.roundCount").value(2))
                .andExpect(jsonPath("$.state").value("LOBBY"))
                .andReturn().getResponse().getContentAsString();

        long gameId = ((Number) JsonPath.read(response, "$.gameId")).longValue();
        Assertions.assertTrue(gameRepository.findById(gameId).isPresent());
    }

    @Test
    void createGame_rejectsInvalidRequest() throws Exception {
        String host = registerUser();

        mockMvc.perform(post("/api/v1/game/create").principal(authentication(host))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxPlayers\":0,\"animeIds\":[]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void joinGame_addsPlayerToLobby() throws Exception {
        String host = registerUser();
        String player = registerUser();
        GameFixture game = createGame(host, 1);

        mockMvc.perform(post("/api/v1/game/join").principal(authentication(player))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"gameCode\":\"" + game.code() + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gameId").value(game.id()))
                .andExpect(jsonPath("$.gameCode").value(game.code()));

        mockMvc.perform(get("/api/v1/game/{id}", game.id()).principal(authentication(host)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.joinedPlayers").value(1));
    }

    @Test
    void joinGame_rejectsMalformedGameCode() throws Exception {
        String player = registerUser();

        mockMvc.perform(post("/api/v1/game/join").principal(authentication(player))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"gameCode\":\"12\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void startGame_startsLobbyForHostAfterPlayerJoins() throws Exception {
        String host = registerUser();
        GameFixture game = createGame(host, 1);
        joinGame(game, registerUser());

        mockMvc.perform(post("/api/v1/game/{id}/start", game.id()).principal(authentication(host)))
                .andExpect(status().isNoContent()).andExpect(content().string(""));

        Assertions.assertEquals("IN_PROGRESS",
                gameRepository.findById(game.id()).orElseThrow().getGameState().name());
        Assertions.assertEquals(1, roundRepository.findByGameIdOrderByRoundNumberAsc(game.id()).size());
    }

    @Test
    void startGame_forbidsPlayerAndLeavesLobbyUnchanged() throws Exception {
        String host = registerUser();
        String player = registerUser();
        GameFixture game = createGame(host, 1);
        joinGame(game, player);

        mockMvc.perform(post("/api/v1/game/{id}/start", game.id()).principal(authentication(player)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Only host can start the game"));

        Assertions.assertEquals("LOBBY",
                gameRepository.findById(game.id()).orElseThrow().getGameState().name());
    }

    @Test
    void startGame_conflictsWhenNoPlayerHasJoined() throws Exception {
        String host = registerUser();
        GameFixture game = createGame(host, 1);

        mockMvc.perform(post("/api/v1/game/{id}/start", game.id()).principal(authentication(host)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("At least one player must join before the game can start"));
    }

    @Test
    void closeRound_closesActiveRoundForHost() throws Exception {
        String host = registerUser();
        GameFixture game = startedGame(host, 1);

        mockMvc.perform(post("/api/v1/game/{id}/round/close", game.id()).principal(authentication(host)))
                .andExpect(status().isOk()).andExpect(content().string(""));

        Assertions.assertEquals("CLOSED",
                roundRepository.findByGameIdOrderByRoundNumberAsc(game.id()).getFirst().getStatus().name());
    }

    @Test
    void closeRound_forbidsPlayer() throws Exception {
        String host = registerUser();
        String player = registerUser();
        GameFixture game = startedGame(host, 1, player);

        mockMvc.perform(post("/api/v1/game/{id}/round/close", game.id()).principal(authentication(player)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Only host can close the round"));
    }

    @Test
    void closeRound_conflictsWhenRoundIsAlreadyClosed() throws Exception {
        String host = registerUser();
        GameFixture game = startedGame(host, 1);
        closeRound(game, host);

        mockMvc.perform(post("/api/v1/game/{id}/round/close", game.id()).principal(authentication(host)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("No active round to close"));
    }

    @Test
    void nextRound_finishesGameAfterItsOnlyRoundCloses() throws Exception {
        String host = registerUser();
        GameFixture game = startedGame(host, 1);
        closeRound(game, host);

        mockMvc.perform(post("/api/v1/game/{id}/round/next", game.id()).principal(authentication(host)))
                .andExpect(status().isNoContent()).andExpect(content().string(""));

        Assertions.assertEquals("FINISHED",
                gameRepository.findById(game.id()).orElseThrow().getGameState().name());
    }

    @Test
    void nextRound_forbidsPlayer() throws Exception {
        String host = registerUser();
        String player = registerUser();
        GameFixture game = startedGame(host, 1, player);

        mockMvc.perform(post("/api/v1/game/{id}/round/next", game.id()).principal(authentication(player)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Only host can advance rounds"));
    }

    @Test
    void nextRound_conflictsWhileCurrentRoundIsActive() throws Exception {
        String host = registerUser();
        GameFixture game = startedGame(host, 1);

        mockMvc.perform(post("/api/v1/game/{id}/round/next", game.id()).principal(authentication(host)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Current round must be closed before next round"));
    }

    @Test
    void leaderboard_returnsRealParticipantsAndScores() throws Exception {
        String host = registerUser();
        String player = registerUser();
        GameFixture game = createGame(host, 1);
        joinGame(game, player);

        mockMvc.perform(get("/api/v1/game/{id}/leaderboard", game.id()).principal(authentication(host)))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].username").value(player))
                .andExpect(jsonPath("$[0].score").value(0));
    }

    @Test
    void leaderboard_forbidsOutsider() throws Exception {
        String host = registerUser();
        GameFixture game = createGame(host, 1);
        String outsider = registerUser();

        mockMvc.perform(get("/api/v1/game/{id}/leaderboard", game.id()).principal(authentication(outsider)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("User is not a participant in this game"));
    }

    @Test
    void gameSnapshot_returnsPersistedGameAndPlayerCount() throws Exception {
        String host = registerUser();
        String player = registerUser();
        GameFixture game = createGame(host, 2);
        joinGame(game, player);

        mockMvc.perform(get("/api/v1/game/{id}", game.id()).principal(authentication(host)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gameCode").value(game.code()))
                .andExpect(jsonPath("$.state").value("LOBBY"))
                .andExpect(jsonPath("$.maxPlayers").value(2))
                .andExpect(jsonPath("$.joinedPlayers").value(1));
    }

    @Test
    void gameSnapshot_forbidsOutsider() throws Exception {
        String host = registerUser();
        GameFixture game = createGame(host, 1);

        mockMvc.perform(get("/api/v1/game/{id}", game.id()).principal(authentication(registerUser())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("User is not a participant in this game"));
    }

    @Test
    void currentRound_returnsRoundCreatedWhenGameStarts() throws Exception {
        String host = registerUser();
        String player = registerUser();
        GameFixture game = startedGame(host, 1, player);

        mockMvc.perform(get("/api/v1/game/{id}/round/current", game.id()).principal(authentication(player)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roundId").isNumber())
                .andExpect(jsonPath("$.roundNumber").value(1))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.points").value(100))
                .andExpect(jsonPath("$.endsAt").isNotEmpty())
                .andExpect(jsonPath("$.openingUrl").isNotEmpty())
                .andExpect(jsonPath("$.answerSubmitted").value(false));
    }

    @Test
    void currentRound_returnsNotFoundBeforeGameStarts() throws Exception {
        String host = registerUser();
        GameFixture game = createGame(host, 1);

        mockMvc.perform(get("/api/v1/game/{id}/round/current", game.id()).principal(authentication(host)))
                .andExpect(status().isNotFound()); // no active round exists before the game starts
    }

    @Test
    void currentRound_forbidsOutsiderAfterGameStarts() throws Exception {
        String host = registerUser();
        GameFixture game = startedGame(host, 1);

        mockMvc.perform(get("/api/v1/game/{id}/round/current", game.id()).principal(authentication(registerUser())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Not a participant in this game"));
    }

    @Test
    void currentRoundAnswerStatuses_returnsRealPlayerStatusForHost() throws Exception {
        String host = registerUser();
        String player = registerUser();
        GameFixture game = startedGame(host, 1, player);

        mockMvc.perform(get("/api/v1/game/{id}/round/current/answers", game.id()).principal(authentication(host)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeRound.status").value("ACTIVE"))
                .andExpect(jsonPath("$.statuses", hasSize(1)))
                .andExpect(jsonPath("$.statuses[0].username").value(player))
                .andExpect(jsonPath("$.statuses[0].answered").value(false));
    }

    @Test
    void currentRoundAnswerStatuses_forbidsNonHost() throws Exception {
        String host = registerUser();
        String player = registerUser();
        GameFixture game = startedGame(host, 1, player);

        mockMvc.perform(get("/api/v1/game/{id}/round/current/answers", game.id()).principal(authentication(player)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Only host can view round answer status"));
    }

    @Test
    void currentRoundAnswerStatuses_returnsNotFoundBeforeGameStarts() throws Exception {
        String host = registerUser();
        GameFixture game = createGame(host, 1);

        mockMvc.perform(get("/api/v1/game/{id}/round/current/answers", game.id()).principal(authentication(host)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Active round not found"));
    }

    @Test
    void submitAnswer_forbidsOutsider() throws Exception {
        String host = registerUser();
        GameFixture game = startedGame(host, 1);

        mockMvc.perform(post("/api/v1/game/{id}/answer", game.id()).principal(authentication(registerUser()))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"answerText\":\"Naruto\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("User is not in this game"));
    }

    @Test
    void submitAnswer_conflictsAfterHostClosesRound() throws Exception {
        String host = registerUser();
        String player = registerUser();
        GameFixture game = startedGame(host, 1, player);
        closeRound(game, host);

        mockMvc.perform(post("/api/v1/game/{id}/answer", game.id()).principal(authentication(player))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"answerText\":\"Naruto\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Round is not accepting answers"));
    }

    private GameFixture startedGame(String host, int animeCount, String... players) throws Exception {
        GameFixture game = createGame(host, animeCount);
        for (String player : players) joinGame(game, player);
        if (players.length == 0) joinGame(game, registerUser());
        mockMvc.perform(post("/api/v1/game/{id}/start", game.id()).principal(authentication(host)))
                .andExpect(status().isNoContent());
        return game;
    }

    private GameFixture createGame(String host, int animeCount) throws Exception {
        List<Long> ids = animeIds(animeCount);
        String response = mockMvc.perform(post("/api/v1/game/create").principal(authentication(host))
                        .contentType(MediaType.APPLICATION_JSON).content(createGameJson(6, ids)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return new GameFixture(((Number) JsonPath.read(response, "$.gameId")).longValue(),
                JsonPath.read(response, "$.gameCode"));
    }

    private void joinGame(GameFixture game, String player) throws Exception {
        mockMvc.perform(post("/api/v1/game/join").principal(authentication(player))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"gameCode\":\"" + game.code() + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.gameId").value(game.id()));
    }

    private void closeRound(GameFixture game, String host) throws Exception {
        mockMvc.perform(post("/api/v1/game/{id}/round/close", game.id()).principal(authentication(host)))
                .andExpect(status().isOk());
    }

    private String registerUser() throws Exception {
        String username = "game_it_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        mockMvc.perform(post("/api/v1/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"pass1234\"}"))
                .andExpect(status().isCreated());
        return username;
    }

    private List<Long> animeIds(int count) {
        List<Long> ids = new ArrayList<>();
        for (Anime anime : animeRepository.findAll()) {
            ids.add(anime.getId());
            if (ids.size() == count) break;
        }
        if (ids.size() < count) throw new IllegalStateException("Not enough seeded anime records for integration test");
        return ids;
    }

    private String createGameJson(int maxPlayers, List<Long> animeIds) {
        return "{\"maxPlayers\":" + maxPlayers + ",\"animeIds\":" + animeIds + "}";
    }

    private Authentication authentication(String username) {
        return UsernamePasswordAuthenticationToken.unauthenticated(username, "not-used");
    }

    private record GameFixture(long id, String code) { }
}
