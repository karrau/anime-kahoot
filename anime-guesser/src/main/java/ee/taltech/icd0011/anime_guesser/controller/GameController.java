package ee.taltech.icd0011.anime_guesser.controller;

import ee.taltech.icd0011.anime_guesser.dto.AnswerResultResponse;
import ee.taltech.icd0011.anime_guesser.dto.CreateGameRequest;
import ee.taltech.icd0011.anime_guesser.dto.CreateGameResponse;
import ee.taltech.icd0011.anime_guesser.dto.JoinGameRequest;
import ee.taltech.icd0011.anime_guesser.dto.LeaderboardEntryResponse;
import ee.taltech.icd0011.anime_guesser.dto.StartGameRequest;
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
    public ResponseEntity<CreateGameResponse> createGame(
            @RequestBody @Valid CreateGameRequest createGameRequest,
            Authentication authentication
    ) {
        CreateGameResponse createdGame = gameService.createGame(createGameRequest, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(createdGame);
    }

    @PostMapping("/join")
    public ResponseEntity<Void> joinGame(@RequestBody @Valid JoinGameRequest request, Authentication authentication) {
        gameService.joinGame(request.gameCode(), authentication.getName());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{id}/start")
    public ResponseEntity<Void> startGame(
            @PathVariable("id") Long gameId,
            @RequestBody @Valid StartGameRequest request,
            Authentication authentication
    ) {
        gameService.startGame(gameId, request.animeIds(), authentication.getName());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{id}/answer")
    public ResponseEntity<AnswerResultResponse> submitAnswer(
            @PathVariable("id") Long gameId,
            @RequestBody @Valid SubmitAnswerRequest request,
            Authentication authentication
    ) {
        RoundAnswer answer = answerService.submitAnswer(gameId, authentication.getName(), request.answerText());
        return ResponseEntity.ok(new AnswerResultResponse(answer.getRoundId(), answer.getIsCorrect(), answer.getAwardedPoints()));
    }

    @PostMapping("/{id}/round/close")
    public ResponseEntity<Void> closeRound(@PathVariable("id") Long gameId) {
        boolean closed = roundService.closeRoundIfEligible(gameId);
        return closed ? ResponseEntity.ok().build() : ResponseEntity.status(HttpStatus.CONFLICT).build();
    }

    @GetMapping("/{id}/leaderboard")
    public ResponseEntity<List<LeaderboardEntryResponse>> leaderboard(@PathVariable("id") Long gameId) {
        List<LeaderboardEntryResponse> leaderboard = gameService.leaderboard(gameId).stream()
                .map(this::toLeaderboardEntry)
                .toList();
        return ResponseEntity.ok(leaderboard);
    }

    private LeaderboardEntryResponse toLeaderboardEntry(GamePlayer player) {
        return new LeaderboardEntryResponse(player.getUserId(), player.getScore());
    }
}
