package ee.taltech.icd0011.anime_guesser.EndToEnd;

import com.jayway.jsonpath.JsonPath;
import ee.taltech.icd0011.anime_guesser.model.Anime;
import ee.taltech.icd0011.anime_guesser.model.Round;
import ee.taltech.icd0011.anime_guesser.constants.RoundStatus;
import ee.taltech.icd0011.anime_guesser.repository.AnimeRepository;
import ee.taltech.icd0011.anime_guesser.repository.RoundRepository;
import ee.taltech.icd0011.anime_guesser.service.RoundService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "game.round.duration-sec=2",
        "game.round.auto-close-interval-ms=100"
})
@AutoConfigureMockMvc
@Transactional
class EndToEndTest {
    @Autowired MockMvc mockMvc;
    @Autowired AnimeRepository animeRepository;
    @Autowired RoundRepository roundRepository;
    @Autowired RoundService roundService;

    @Test
    void hostAndTwoPlayersCompleteThreeRounds() throws Exception {
        String runId = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        String hostUsername = "e2e_host_" + runId;
        String playerOneUsername = "e2e_p1_" + runId;
        String playerTwoUsername = "e2e_p2_" + runId;
        String hostToken = registerAndLogin(hostUsername);
        String playerOneToken = registerAndLogin(playerOneUsername);
        String playerTwoToken = registerAndLogin(playerTwoUsername);

        String animeJson = mockMvc.perform(get("/api/v1/anime").header("Authorization", bearer(hostToken)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(animeJson, "$[0:3].id");
        long firstAnimeId = ids.get(0).longValue();
        long secondAnimeId = ids.get(1).longValue();
        long thirdAnimeId = ids.get(2).longValue();

        String createdJson = mockMvc.perform(post("/api/v1/game/create")
                        .header("Authorization", bearer(hostToken)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxPlayers\":2,\"animeIds\":[" + firstAnimeId + "," + secondAnimeId + "," + thirdAnimeId + "]}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.roundCount").value(3))
                .andReturn().getResponse().getContentAsString();
        long gameId = ((Number) JsonPath.read(createdJson, "$.gameId")).longValue();
        String code = JsonPath.read(createdJson, "$.gameCode");

        joinGame(code, playerOneToken, gameId);
        joinGame(code, playerTwoToken, gameId);
        mockMvc.perform(get("/api/v1/game/{id}", gameId).header("Authorization", bearer(hostToken)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.joinedPlayers").value(2));

        mockMvc.perform(post("/api/v1/game/{id}/start", gameId).header("Authorization", bearer(hostToken)))
                .andExpect(status().isNoContent());

        // Check the initial snapshot and leaderboard through the same endpoints used by the frontend.
        assertSnapshot(gameId, playerOneToken, "IN_PROGRESS");
        assertLeaderboard(gameId, hostToken, playerOneUsername, 0, playerTwoUsername);

        // Round 1 — Arrange: both players have not answered yet.
        // Act: one answers correctly and the other answers incorrectly.
        // Assert: answer state, round progression, snapshot, and leaderboard reflect round 1.
        currentRound(gameId, playerOneToken, 1);
        answerStatuses(gameId, hostToken, playerOneUsername, false, playerTwoUsername);
        Round firstRound = roundRepository.findByGameIdAndStatus(gameId, RoundStatus.ACTIVE).orElseThrow();
        Anime firstAnime = animeRepository.findById(firstRound.getAnimeId()).orElseThrow();
        submitAnswer(gameId, playerOneToken, firstAnime.getAnimeName(), true, 100);
        answerStatuses(gameId, hostToken, playerOneUsername, true, playerTwoUsername);
        submitAnswer(gameId, playerTwoToken, "not the anime title", false, 0);
        answerStatusesWhenRoundClosed(gameId, hostToken, playerOneUsername, playerTwoUsername);
        mockMvc.perform(post("/api/v1/game/{id}/round/next", gameId).header("Authorization", bearer(hostToken)))
                .andExpect(status().isNoContent());
        assertSnapshot(gameId, playerOneToken, "IN_PROGRESS");
        assertLeaderboard(gameId, hostToken, playerOneUsername, 100, playerTwoUsername);

        // Round 2 — Arrange: neither player has answered.
        // Act: host force-closes the round and players try late answers.
        // Assert: late answers are rejected, then snapshot and leaderboard remain correct.
        currentRound(gameId, playerOneToken, 2);
        answerStatuses(gameId, hostToken, playerOneUsername, false, playerTwoUsername);
        mockMvc.perform(post("/api/v1/game/{id}/round/close", gameId).header("Authorization", bearer(hostToken)))
                .andExpect(status().isOk());
        submitAnswerConflict(gameId, playerOneToken);
        submitAnswerConflict(gameId, playerTwoToken);
        mockMvc.perform(post("/api/v1/game/{id}/round/next", gameId).header("Authorization", bearer(hostToken)))
                .andExpect(status().isNoContent());
        assertSnapshot(gameId, playerOneToken, "IN_PROGRESS");
        assertLeaderboard(gameId, hostToken, playerOneUsername, 100, playerTwoUsername);

        // Round 3 — Arrange: both players have not answered.
        // Act: leave the round unanswered until its timer closes it.
        // Assert: game finishes with the expected snapshot and final leaderboard.
        currentRound(gameId, playerOneToken, 3);
        answerStatuses(gameId, hostToken, playerOneUsername, false, playerTwoUsername);
        waitUntilRoundHasClosed(gameId, playerOneToken);
        mockMvc.perform(post("/api/v1/game/{id}/round/next", gameId).header("Authorization", bearer(hostToken)))
                .andExpect(status().isNoContent());

        assertSnapshot(gameId, playerOneToken, "FINISHED");
        assertLeaderboard(gameId, hostToken, playerOneUsername, 100, playerTwoUsername);
    }

    private void assertSnapshot(long gameId, String token, String state) throws Exception {
        mockMvc.perform(get("/api/v1/game/{id}", gameId).header("Authorization", bearer(token)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.state").value(state));
    }

    private void assertLeaderboard(long gameId, String token, String playerOneUsername, int playerOneScore,
                                   String playerTwoUsername) throws Exception {
        mockMvc.perform(get("/api/v1/game/{id}/leaderboard", gameId).header("Authorization", bearer(token)))
                .andExpect(status().isOk()).andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(2)))
                .andExpect(jsonPath("$[0].username").value(playerOneUsername))
                .andExpect(jsonPath("$[0].score").value(playerOneScore))
                .andExpect(jsonPath("$[1].username").value(playerTwoUsername))
                .andExpect(jsonPath("$[1].score").value(0));
    }

    private void currentRound(long gameId, String token, int number) throws Exception {
        mockMvc.perform(get("/api/v1/game/{id}/round/current", gameId).header("Authorization", bearer(token)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.roundNumber").value(number));
    }

    private void answerStatuses(long gameId, String hostToken, String playerOneUsername, boolean playerOneAnswered,
                                String playerTwoUsername) throws Exception {
        assertAnswerStatuses(gameId, hostToken, "ACTIVE", playerOneUsername, playerOneAnswered,
                playerTwoUsername, false);
    }

    private void answerStatusesWhenRoundClosed(long gameId, String hostToken, String playerOneUsername,
                                               String playerTwoUsername) throws Exception {
        assertAnswerStatuses(gameId, hostToken, "CLOSED", playerOneUsername, true,
                playerTwoUsername, true);
    }

    private void assertAnswerStatuses(long gameId, String hostToken, String roundStatus,
                                      String playerOneUsername, boolean playerOneAnswered,
                                      String playerTwoUsername, boolean playerTwoAnswered) throws Exception {
        mockMvc.perform(get("/api/v1/game/{id}/round/current/answers", gameId)
                        .header("Authorization", bearer(hostToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeRound.status").value(roundStatus))
                .andExpect(jsonPath("$.statuses", org.hamcrest.Matchers.hasSize(2)))
                .andExpect(jsonPath("$.statuses[?(@.username == '%s')].answered".formatted(playerOneUsername))
                        .value(org.hamcrest.Matchers.contains(playerOneAnswered)))
                .andExpect(jsonPath("$.statuses[?(@.username == '%s')].answered".formatted(playerTwoUsername))
                        .value(org.hamcrest.Matchers.contains(playerTwoAnswered)));
    }

    private void submitAnswer(long gameId, String token, String answer, boolean correct, int points) throws Exception {
        mockMvc.perform(post("/api/v1/game/{id}/answer", gameId).header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"answerText\":\"" + answer + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.correct").value(correct))
                .andExpect(jsonPath("$.awardedPoints").value(points));
    }

    private void submitAnswerConflict(long gameId, String token) throws Exception {
        mockMvc.perform(post("/api/v1/game/{id}/answer", gameId).header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"answerText\":\"late answer\"}"))
                .andExpect(status().isConflict());
    }

    private void waitUntilRoundHasClosed(long gameId, String token) throws Exception {
        Thread.sleep(2100);
        // Run the same expiry sweep used by the scheduled task inside the test transaction.
        roundService.closeExpiredRounds();
        mockMvc.perform(get("/api/v1/game/{id}/round/current", gameId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNotFound());
    }

    private void joinGame(String code, String token, long gameId) throws Exception {
        mockMvc.perform(post("/api/v1/game/join").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"gameCode\":\"" + code + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.gameId").value(gameId));
    }

    private String registerAndLogin(String username) throws Exception {
        String password = "pass1234";
        mockMvc.perform(post("/api/v1/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isCreated());
        String response = mockMvc.perform(post("/api/v1/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.token");
    }

    private String bearer(String token) { return "Bearer " + token; }
}
