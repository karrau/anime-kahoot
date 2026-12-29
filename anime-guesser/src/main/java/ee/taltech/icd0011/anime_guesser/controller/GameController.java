package ee.taltech.icd0011.anime_guesser.controller;

import ee.taltech.icd0011.anime_guesser.dto.AnswerResultResponse;
import ee.taltech.icd0011.anime_guesser.dto.CurrentRoundResponse;
import ee.taltech.icd0011.anime_guesser.dto.CreateGameRequest;
import ee.taltech.icd0011.anime_guesser.dto.CreateGameResponse;
import ee.taltech.icd0011.anime_guesser.dto.GameSnapshotResponse;
import ee.taltech.icd0011.anime_guesser.dto.JoinGameRequest;
import ee.taltech.icd0011.anime_guesser.dto.JoinGameResponse;
import ee.taltech.icd0011.anime_guesser.dto.PlayerRoundAnswerStatusResponse;
import ee.taltech.icd0011.anime_guesser.dto.LeaderboardEntryResponse;

import ee.taltech.icd0011.anime_guesser.dto.SubmitAnswerRequest;
import ee.taltech.icd0011.anime_guesser.model.GamePlayer;
import ee.taltech.icd0011.anime_guesser.model.RoundAnswer;
import ee.taltech.icd0011.anime_guesser.service.AnswerService;
import ee.taltech.icd0011.anime_guesser.service.GameService;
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
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.List;

@RestController
@RequestMapping("api/v1/game")
@Tag(name = "Games", description = "Create games, join players, manage rounds and view scores")
@SecurityRequirement(name = "bearerAuth")
public class GameController {

    private final GameService gameService;
    private final AnswerService answerService;

    public GameController(GameService gameService, AnswerService answerService) {
        this.gameService = gameService;
        this.answerService = answerService;
    }

    @PostMapping("/create")
    @Operation(summary = "Create a game", description = "Creates a lobby for the authenticated user using the selected anime.")
    @ApiResponse(responseCode = "201", description = "Game created")
    @ApiResponse(responseCode = "400", description = "Invalid request or anime selection")
    @ApiResponse(responseCode = "401", description = "Authentication is required")
    @ResponseStatus(HttpStatus.CREATED)
    public CreateGameResponse createGame(
            @RequestBody @Valid CreateGameRequest createGameRequest,
            Authentication authentication
    ) {
        return gameService.createGame(createGameRequest, authentication.getName());
    }

    @PostMapping("/join")
    @Operation(summary = "Join a game", description = "Joins an open lobby using its four digit game code.")
    @ApiResponse(responseCode = "200", description = "Joined the game")
    @ApiResponse(responseCode = "404", description = "Game code was not found")
    @ApiResponse(responseCode = "409", description = "Game is full, already started, or user has already joined")
    @ResponseStatus(HttpStatus.OK)
    public JoinGameResponse joinGame(@RequestBody @Valid JoinGameRequest request, Authentication authentication) {
        return gameService.joinGame(request.gameCode(), authentication.getName());
    }

    @PostMapping("/{id}/start")
    @Operation(summary = "Start a game", description = "Starts the lobby and activates its first round. Only the host can start the game.")
    @ApiResponse(responseCode = "204", description = "Game started")
    @ApiResponse(responseCode = "403", description = "Only the host can start the game")
    @ApiResponse(responseCode = "404", description = "Game was not found")
    @ApiResponse(responseCode = "409", description = "Game is not in the lobby state")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void startGame(
            @PathVariable("id") Long gameId,
            Authentication authentication
    ) {
        gameService.startGame(gameId, authentication.getName());
    }

    @PostMapping("/{id}/answer")
    @Operation(summary = "Submit an answer", description = "Submits one answer for the authenticated player in the active round.")
    @ApiResponse(responseCode = "200", description = "Answer evaluated")
    @ApiResponse(responseCode = "400", description = "Invalid answer request")
    @ApiResponse(responseCode = "403", description = "User is not a participant in this game")
    @ApiResponse(responseCode = "404", description = "Game, round, or anime was not found")
    @ApiResponse(responseCode = "409", description = "Game or round is not accepting answers, or an answer was already submitted")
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
    @Operation(summary = "Force-close the active round", description = "Immediately closes the active round. Only the host may do this.")
    @ApiResponse(responseCode = "200", description = "Round closed")
    @ApiResponse(responseCode = "403", description = "Only the host can close the round")
    @ApiResponse(responseCode = "401", description = "Authentication is required")
    @ApiResponse(responseCode = "409", description = "There is no active round to close")
    public ResponseEntity<Void> closeRound(@PathVariable("id") Long gameId, Authentication authentication) {
        gameService.forceCloseRound(gameId, authentication.getName());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{id}/round/next")
    @Operation(summary = "Advance to the next round", description = "Activates the next round or finishes the game. Only the host can advance rounds.")
    @ApiResponse(responseCode = "204", description = "Advanced or game finished")
    @ApiResponse(responseCode = "403", description = "Only the host can advance rounds")
    @ApiResponse(responseCode = "404", description = "Game was not found")
    @ApiResponse(responseCode = "409", description = "Current round is still active or game is not in progress")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void nextRound(@PathVariable("id") Long gameId, Authentication authentication) {
        gameService.advanceRound(gameId, authentication.getName());
    }

    @GetMapping("/{id}/leaderboard")
    @Operation(summary = "Get the leaderboard", description = "Returns game participants ordered by score, highest first.")
    @ApiResponse(responseCode = "200", description = "Leaderboard returned")
    @ApiResponse(responseCode = "401", description = "Authentication is required")
    @ApiResponse(responseCode = "403", description = "User is not a participant in this game")
    @ResponseStatus(HttpStatus.OK)
    public List<LeaderboardEntryResponse> leaderboard(@PathVariable("id") Long gameId, Authentication authentication) {
        return gameService.leaderboard(gameId, authentication.getName()).stream()
                .map(player -> new LeaderboardEntryResponse(player.getUserId(), player.getScore()))
                .toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a game snapshot", description = "Returns current game state and round progress for a participant.")
    @ApiResponse(responseCode = "200", description = "Game snapshot returned")
    @ApiResponse(responseCode = "403", description = "User is not a participant in this game")
    @ApiResponse(responseCode = "404", description = "Game was not found")
    @ResponseStatus(HttpStatus.OK)
    public GameSnapshotResponse gameSnapshot(@PathVariable("id") Long gameId, Authentication authentication) {
        return gameService.getGameSnapshot(gameId, authentication.getName());
    }

    @GetMapping("/{id}/round/current")
    @Operation(summary = "Get the current round", description = "Returns current round details, including the opening URL and whether this player has answered.")
    @ApiResponse(responseCode = "200", description = "Current round returned")
    @ApiResponse(responseCode = "403", description = "User is not a participant in this game")
    @ApiResponse(responseCode = "404", description = "Game or active round was not found")
    @ResponseStatus(HttpStatus.OK)
    public CurrentRoundResponse currentRound(
            @PathVariable("id") Long gameId,
            Authentication authentication
    ) {
        return gameService.getCurrentRound(gameId, authentication.getName());
    }

    @GetMapping("/{id}/round/current/answers")
    @Operation(summary = "Get current round answer status", description = "Returns whether each participant has answered. Only the host may view this information.")
    @ApiResponse(responseCode = "200", description = "Answer statuses returned")
    @ApiResponse(responseCode = "403", description = "Only the host can view answer statuses")
    @ApiResponse(responseCode = "404", description = "Game or active round was not found")
    public List<PlayerRoundAnswerStatusResponse> currentRoundAnswerStatuses(
            @PathVariable("id") Long gameId,
            Authentication authentication
    ) {
        return gameService.getRoundAnswerStatuses(gameId, authentication.getName());
    }
}
