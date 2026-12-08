package ee.taltech.icd0011.anime_guesser.controller;

import ee.taltech.icd0011.anime_guesser.dto.AnswerResultResponse;
import ee.taltech.icd0011.anime_guesser.dto.CurrentRoundResponse;
import ee.taltech.icd0011.anime_guesser.dto.CreateGameRequest;
import ee.taltech.icd0011.anime_guesser.dto.CreateGameResponse;
import ee.taltech.icd0011.anime_guesser.dto.GameSnapshotResponse;
import ee.taltech.icd0011.anime_guesser.dto.JoinGameRequest;
import ee.taltech.icd0011.anime_guesser.dto.JoinGameResponse;
import ee.taltech.icd0011.anime_guesser.dto.LeaderboardEntryResponse;

import ee.taltech.icd0011.anime_guesser.dto.SubmitAnswerRequest;
import ee.taltech.icd0011.anime_guesser.model.GamePlayer;
import ee.taltech.icd0011.anime_guesser.model.RoundAnswer;
import ee.taltech.icd0011.anime_guesser.service.AnswerService;
import ee.taltech.icd0011.anime_guesser.service.GameService;
import ee.taltech.icd0011.anime_guesser.service.RoundService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("api/v1/game")
public class GameController {

    private final GameService gameService;
    private final RoundService roundService;
    private final AnswerService answerService;

    public GameController(GameService gameService, RoundService roundService, AnswerService answerService) {
        this.gameService = gameService;
        this.roundService = roundService;
        this.answerService = answerService;
    }

    @PostMapping("/create")
    @ResponseStatus(HttpStatus.CREATED)
    public CreateGameResponse createGame(
            @RequestBody @Valid CreateGameRequest createGameRequest,
            Authentication authentication
    ) {
        return gameService.createGame(createGameRequest, authentication.getName());
    }

    @PostMapping("/join")
    @ResponseStatus(HttpStatus.OK)
    public JoinGameResponse joinGame(@RequestBody @Valid JoinGameRequest request, Authentication authentication) {
        return gameService.joinGame(request.gameCode(), authentication.getName());
    }

    @PostMapping("/{id}/start")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void startGame(
            @PathVariable("id") Long gameId,
            Authentication authentication
    ) {
        gameService.startGame(gameId, authentication.getName());
    }

    @PostMapping("/{id}/answer")
    @ResponseStatus(HttpStatus.OK)
    public AnswerResultResponse submitAnswer(
            @PathVariable("id") Long gameId,
            @RequestBody @Valid SubmitAnswerRequest request,
            Authentication authentication
    ) {
        RoundAnswer answer = answerService.submitAnswer(gameId, authentication.getName(), request.answerText());
        return new AnswerResultResponse(answer.getRoundId(), answer.getIsCorrect(), answer.getAwardedPoints());
    }

    @PostMapping("/{id}/round/close")
    public ResponseEntity<Void> closeRound(@PathVariable("id") Long gameId) {
        boolean closed = roundService.closeRoundIfEligible(gameId);
        return closed ? ResponseEntity.ok().build() : ResponseEntity.status(HttpStatus.CONFLICT).build();
    }

    @PostMapping("/{id}/round/next")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void nextRound(@PathVariable("id") Long gameId, Authentication authentication) {
        gameService.advanceRound(gameId, authentication.getName());
    }

    @GetMapping("/{id}/leaderboard")
    @ResponseStatus(HttpStatus.OK)
    public List<LeaderboardEntryResponse> leaderboard(@PathVariable("id") Long gameId, Authentication authentication) {
        return gameService.leaderboard(gameId, authentication.getName()).stream()
                .map(player -> new LeaderboardEntryResponse(player.getUserId(), player.getScore()))
                .toList();
    }

    @GetMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public GameSnapshotResponse gameSnapshot(@PathVariable("id") Long gameId, Authentication authentication) {
        return gameService.getGameSnapshot(gameId, authentication.getName());
    }

    @GetMapping("/{id}/round/current")
    @ResponseStatus(HttpStatus.OK)
    public CurrentRoundResponse currentRound(
            @PathVariable("id") Long gameId,
            Authentication authentication
    ) {
        return gameService.getCurrentRound(gameId, authentication.getName());
    }
}
