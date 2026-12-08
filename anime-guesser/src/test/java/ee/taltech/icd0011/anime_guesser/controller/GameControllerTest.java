package ee.taltech.icd0011.anime_guesser.controller;

import ee.taltech.icd0011.anime_guesser.constants.GameState;
import ee.taltech.icd0011.anime_guesser.dto.CreateGameResponse;
import ee.taltech.icd0011.anime_guesser.dto.JoinGameResponse;
import ee.taltech.icd0011.anime_guesser.service.AnswerService;
import ee.taltech.icd0011.anime_guesser.service.GameService;
import ee.taltech.icd0011.anime_guesser.service.RoundService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.core.Authentication;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(GameController.class)
class GameControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private GameService gameService;
    @MockitoBean private RoundService roundService;
    @MockitoBean private AnswerService answerService;

    @Test
    void createGame_bindsJsonAndReturnsCreatedResponse() throws Exception {
        when(gameService.createGame(any(), eq("host")))
                .thenReturn(new CreateGameResponse(1L, 6, 2, "1234", GameState.LOBBY));

        mockMvc.perform(post("/api/v1/game/create").principal(authentication("host"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxPlayers\":6,\"animeIds\":[1,2]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.gameId").value(1))
                .andExpect(jsonPath("$.roundCount").value(2))
                .andExpect(jsonPath("$.state").value("LOBBY"));

        verify(gameService).createGame(any(), eq("host"));
    }

    @Test
    void createGame_rejectsInvalidRequestBeforeCallingService() throws Exception {
        mockMvc.perform(post("/api/v1/game/create").principal(authentication("host"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxPlayers\":0,\"animeIds\":[]}"))
                .andExpect(status().isBadRequest());

        verify(gameService, never()).createGame(any(), any());
    }

    @Test
    void joinGame_returnsGameDetails() throws Exception {
        when(gameService.joinGame("1234", "player"))
                .thenReturn(new JoinGameResponse(8L, "1234", GameState.LOBBY));

        mockMvc.perform(post("/api/v1/game/join").principal(authentication("player"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"gameCode\":\"1234\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gameId").value(8))
                .andExpect(jsonPath("$.gameCode").value("1234"));
    }

    @Test
    void joinGame_rejectsMalformedGameCode() throws Exception {
        mockMvc.perform(post("/api/v1/game/join").principal(authentication("player"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"gameCode\":\"12\"}"))
                .andExpect(status().isBadRequest());

        verify(gameService, never()).joinGame(any(), any());
    }

    private Authentication authentication(String username) {
        return UsernamePasswordAuthenticationToken.unauthenticated(username, "not-used");
    }
}
