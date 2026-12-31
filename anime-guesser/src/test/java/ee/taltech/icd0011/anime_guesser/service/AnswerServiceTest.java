package ee.taltech.icd0011.anime_guesser.service;

import ee.taltech.icd0011.anime_guesser.constants.GameState;
import ee.taltech.icd0011.anime_guesser.constants.RoundStatus;
import ee.taltech.icd0011.anime_guesser.model.Anime;
import ee.taltech.icd0011.anime_guesser.model.Game;
import ee.taltech.icd0011.anime_guesser.model.GamePlayer;
import ee.taltech.icd0011.anime_guesser.model.Round;
import ee.taltech.icd0011.anime_guesser.model.User;
import ee.taltech.icd0011.anime_guesser.repository.AnimeRepository;
import ee.taltech.icd0011.anime_guesser.repository.GamePlayerRepository;
import ee.taltech.icd0011.anime_guesser.repository.RoundAnswerRepository;
import ee.taltech.icd0011.anime_guesser.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.AssertionsForClassTypes.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnswerServiceTest {

    @Mock private GameService gameService;
    @Mock private RoundService roundService;
    @Mock private UserRepository userRepository;
    @Mock private AnimeRepository animeRepository;
    @Mock private GamePlayerRepository gamePlayerRepository;
    @Mock private RoundAnswerRepository roundAnswerRepository;

    @InjectMocks private AnswerService answerService;

    private Game game;
    private User player;
    private GamePlayer gamePlayer;
    private Round activeRound;

    @BeforeEach
    void setUp() {
        game = new Game();
        game.setId(5L);
        game.setGameState(GameState.IN_PROGRESS);
        player = new User(9L, "player", "encoded");
        gamePlayer = new GamePlayer();
        gamePlayer.setGameId(5L);
        gamePlayer.setUserId(9L);
        gamePlayer.setScore(20);
        activeRound = Round.builder()
                .id(12L).gameId(5L).roundNumber(1).animeId(3L).points(100).durationSec(30)
                .status(RoundStatus.ACTIVE).startedAt(LocalDateTime.now().minusSeconds(1)).build();
    }

    private void stubValidPlayerAndRound() {
        when(gameService.getGameById(5L)).thenReturn(game);
        when(userRepository.findByUsername("player")).thenReturn(Optional.of(player));
        when(gamePlayerRepository.findByGameIdAndUserId(5L, 9L)).thenReturn(Optional.of(gamePlayer));
        when(roundService.getActiveRound(5L)).thenReturn(activeRound);
    }

    private void stubAvailableAnswer() {
        stubValidPlayerAndRound();
        when(roundAnswerRepository.existsByRoundIdAndUserId(12L, 9L)).thenReturn(false);
        when(roundAnswerRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void submitAnswer_awardsPointsForNormalizedCorrectAnswer() {
        // Arrange
        stubAvailableAnswer();
        when(animeRepository.findById(3L)).thenReturn(Optional.of(new Anime(3L, "Attack on Titan")));

        // Act
        var result = answerService.submitAnswer(5L, "player", "  ATTACK-on   Titan! ");

        // Assert
        assertThat(result.getIsCorrect()).isTrue();
        assertThat(result.getAwardedPoints()).isEqualTo(100);
        assertThat(gamePlayer.getScore()).isEqualTo(120);
        verify(gamePlayerRepository).save(gamePlayer);
        verify(roundService).closeRoundIfEligible(5L);
    }

    @Test
    void submitAnswer_savesIncorrectAnswerWithoutIncreasingScore() {
        // Arrange
        stubAvailableAnswer();
        when(animeRepository.findById(3L)).thenReturn(Optional.of(new Anime(3L, "Attack on Titan")));

        // Act
        var result = answerService.submitAnswer(5L, "player", "Naruto");

        // Assert
        assertThat(result.getIsCorrect()).isFalse();
        assertThat(result.getAwardedPoints()).isZero();
        assertThat(gamePlayer.getScore()).isEqualTo(20);
    }

    @Test
    void submitAnswer_rejectsAnswerWhenGameIsNotInProgress() {
        // Arrange
        game.setGameState(GameState.LOBBY);
        when(gameService.getGameById(5L)).thenReturn(game);

        // Act
        Throwable thrown = catchThrowable(
                () -> answerService.submitAnswer(5L, "player", "Naruto"));

        // Assert
        assertThat(thrown)
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Game is not in progress");
    }

    @Test
    void submitAnswer_rejectsPlayerWhoIsNotInGame() {
        // Arrange
        when(gameService.getGameById(5L)).thenReturn(game);
        when(userRepository.findByUsername("player")).thenReturn(Optional.of(player));
        when(gamePlayerRepository.findByGameIdAndUserId(5L, 9L)).thenReturn(Optional.empty());

        // Act
        Throwable thrown = catchThrowable(
                () -> answerService.submitAnswer(5L, "player", "Naruto"));

        // Assert
        assertThat(thrown)
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("User is not in this game");
    }

    @Test
    void submitAnswer_rejectsAnswerWhenRoundIsClosed() {
        // Arrange
        when(gameService.getGameById(5L)).thenReturn(game);
        when(userRepository.findByUsername("player")).thenReturn(Optional.of(player));
        when(gamePlayerRepository.findByGameIdAndUserId(5L, 9L)).thenReturn(Optional.of(gamePlayer));
        when(roundService.getActiveRound(5L))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Active round not found"));

        // Act
        Throwable thrown = catchThrowable(() -> answerService.submitAnswer(5L, "player", "Naruto"));

        // Assert
        assertThat(thrown)
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Round is not accepting answers");
        assertThat(((ResponseStatusException) thrown).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void submitAnswer_rejectsAnswerAfterRoundDeadline() {
        // Arrange
        stubValidPlayerAndRound();
        activeRound.setStartedAt(LocalDateTime.now().minusSeconds(60));

        // Act
        Throwable thrown = catchThrowable(
                () -> answerService.submitAnswer(5L, "player", "Naruto"));

        // Assert
        assertThat(thrown)
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Round has ended");
    }

    @Test
    void submitAnswer_rejectsDuplicateAnswer() {
        // Arrange
        stubValidPlayerAndRound();
        when(roundAnswerRepository.existsByRoundIdAndUserId(12L, 9L)).thenReturn(true);

        // Act
        Throwable thrown = catchThrowable(
                () -> answerService.submitAnswer(5L, "player", "Naruto"));

        // Assert
        assertThat(thrown)
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("already answered");
    }

    @Test
    void submitAnswer_beforeRoundHasStarted() {
        // Arrange
        stubValidPlayerAndRound();
        activeRound.setStartedAt(null);

        // Act
        Throwable thrown = catchThrowable(
                () -> answerService.submitAnswer(5L, "player", "Naruto"));

        // Assert
        assertThat(thrown)
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Round has not started");
    }
}
