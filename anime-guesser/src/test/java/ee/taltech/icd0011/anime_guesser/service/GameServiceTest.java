package ee.taltech.icd0011.anime_guesser.service;

import ee.taltech.icd0011.anime_guesser.constants.GameState;
import ee.taltech.icd0011.anime_guesser.constants.RoundStatus;
import ee.taltech.icd0011.anime_guesser.dto.CreateGameRequest;
import ee.taltech.icd0011.anime_guesser.model.*;
import ee.taltech.icd0011.anime_guesser.repository.AnimeRepository;
import ee.taltech.icd0011.anime_guesser.repository.GamePlayerRepository;
import ee.taltech.icd0011.anime_guesser.repository.GameRepository;
import ee.taltech.icd0011.anime_guesser.repository.OpeningRepository;
import ee.taltech.icd0011.anime_guesser.repository.RoundAnswerRepository;
import ee.taltech.icd0011.anime_guesser.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.AssertionsForClassTypes.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GameServiceTest {

    @Mock private GameRepository gameRepository;
    @Mock private AnimeRepository animeRepository;
    @Mock private OpeningRepository openingRepository;
    @Mock private UserRepository userRepository;
    @Mock private GamePlayerRepository gamePlayerRepository;
    @Mock private RoundAnswerRepository roundAnswerRepository;
    @Mock private RoundService roundService;

    @InjectMocks private GameService gameService;

    private User host;

    @Test
    void createGame_savesLobbyGameAndReturnsItsDetails() {
        // Arrange
        host = new User(1L, "host", "encoded");
        when(userRepository.findByUsername("host")).thenReturn(Optional.ofNullable(host));
        when(animeRepository.findByIdIn(List.of(10L))).thenReturn(List.of(new Anime(10L, "Naruto")));
        when(openingRepository.findByAnimeIdIn(List.of(10L))).thenReturn(List.of(new Opening(20L, 10L, "opening-url")));
        when(gameRepository.save(any(Game.class))).thenAnswer(invocation -> {
            Game saved = invocation.getArgument(0);
            saved.setId(42L);
            return saved;
        });

        // Act
        var result = gameService.createGame(new CreateGameRequest(8, List.of(10L)), "host");

        // Assert
        assertThat(result.gameId()).isEqualTo(42L);
        assertThat(result.maxPlayers()).isEqualTo(8);
        assertThat(result.roundCount()).isEqualTo(1);
        assertThat(result.gameCode()).matches("\\d{4}");
        assertThat(result.state()).isEqualTo(GameState.LOBBY);
        ArgumentCaptor<Game> captor = ArgumentCaptor.forClass(Game.class);
        verify(gameRepository).save(captor.capture());
        assertThat(captor.getValue().getHostId()).isEqualTo(host.getId());
        assertThat(captor.getValue().getGameAnimeIds()).extracting("animeId").containsExactly(10L);
    }

    @Test
    void createGame_rejectsEmptyAnimeSelection() {
        // Arrange
        when(userRepository.findByUsername("host")).thenReturn(Optional.of(new User(1L, "host", "encoded")));
        // Act
        Throwable thrown = catchThrowable(
                () -> gameService.createGame(new CreateGameRequest(8, List.of()), "host"));

        // Assert
        assertThat(thrown)
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Anime list cannot be empty");
    }

    @Test
    void createGame_rejectsAnimeWithoutOpening() {
        // Arrange
        when(userRepository.findByUsername("host")).thenReturn(Optional.of(new User(1L, "host", "encoded")));
        when(animeRepository.findByIdIn(List.of(10L))).thenReturn(List.of(new Anime(10L, "Naruto")));
        when(openingRepository.findByAnimeIdIn(List.of(10L))).thenReturn(List.of());

        // Act
        Throwable thrown = catchThrowable(
                () -> gameService.createGame(new CreateGameRequest(8, List.of(10L)), "host"));

        // Assert
        assertThat(thrown)
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Every anime must have an opening");
    }

    @Test
    void joinGame_savesPlayerWithZeroScore() {
        // Arrange
        Game game = new Game();
        game.setId(42L);
        game.setGameCode("1234");
        game.setGameState(GameState.LOBBY);
        game.setHostId(1L);
        game.setMaxPlayers(4);
        when(gameRepository.findByGameCode("1234")).thenReturn(Optional.of(game));
        when(gamePlayerRepository.countByGameId(42L)).thenReturn(1L);
        when(userRepository.findByUsername("player")).thenReturn(Optional.of(new User(2L, "player", "encoded")));
        when(gamePlayerRepository.existsByGameIdAndUserId(42L, 2L)).thenReturn(false);

        // Act
        var result = gameService.joinGame("1234", "player");

        // Assert
        assertThat(result.gameId()).isEqualTo(42L);
        assertThat(result.gameCode()).isEqualTo("1234");
        ArgumentCaptor<GamePlayer> captor = ArgumentCaptor.forClass(GamePlayer.class);
        verify(gamePlayerRepository).save(captor.capture());
        assertThat(captor.getValue().getGameId()).isEqualTo(42L);
        assertThat(captor.getValue().getUserId()).isEqualTo(2L);
        assertThat(captor.getValue().getScore()).isZero();
    }

    @Test
    void joinGame_rejectsFullLobby() {
        // Arrange
        Game game = new Game();
        game.setId(42L);
        game.setGameState(GameState.LOBBY);
        game.setMaxPlayers(1);
        when(gameRepository.findByGameCode("1234")).thenReturn(Optional.of(game));
        when(gamePlayerRepository.countByGameId(42L)).thenReturn(1L);

        // Act
        Throwable thrown = catchThrowable(() -> gameService.joinGame("1234", "player"));

        // Assert
        assertThat(thrown)
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Game is full");
    }

    @Test
    void joinGame_rejectsGameThatHasStarted() {
        // Arrange
        Game game = new Game();
        game.setId(42L);
        game.setGameState(GameState.IN_PROGRESS);
        game.setMaxPlayers(4);
        when(gameRepository.findByGameCode("1234")).thenReturn(Optional.of(game));

        // Act
        Throwable thrown = catchThrowable(() -> gameService.joinGame("1234", "player"));

        // Assert
        assertThat(thrown)
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Only lobby games can be joined");
    }

    @Test
    void joinGame_rejectsHostJoiningGame() {
        // Arrange
        User host = new User(1L, "host", "encoded");
        when(userRepository.findByUsername("host")).thenReturn(Optional.of(host));

        Game game = new Game();
        game.setId(42L);
        game.setHostId(1L);
        game.setGameState(GameState.LOBBY);
        game.setMaxPlayers(4);

        when(gameRepository.findByGameCode("1234")).thenReturn(Optional.of(game));

        // Act
        Throwable thrown = catchThrowable(() -> gameService.joinGame("1234", "host"));

        // Assert
        assertThat(thrown)
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Host");
    }

    @Test
    void joinGame_rejectsPlayerWhoAlreadyJoined() {
        Game game = new Game();
        game.setId(42L);
        game.setGameState(GameState.LOBBY);
        game.setMaxPlayers(4);
        when(gameRepository.findByGameCode("1234")).thenReturn(Optional.of(game));
        when(gamePlayerRepository.countByGameId(42L)).thenReturn(1L);
        when(userRepository.findByUsername("player")).thenReturn(Optional.of(new User(2L, "player", "encoded")));
        when(gamePlayerRepository.existsByGameIdAndUserId(42L, 2L)).thenReturn(true);

        Throwable thrown = catchThrowable(() -> gameService.joinGame("1234", "player"));

        assertThat(thrown)
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("already joined");
    }

    @Test
    void startGame_allowsHostToStartWhenAtLeastOnePlayerHasJoined() {
        // Arrange
        when(userRepository.findByUsername("host")).thenReturn(Optional.of(new User(1L, "host", "encoded")));
        Game game = new Game();
        game.setId(42L);
        game.setHostId(1L);
        game.setGameState(GameState.LOBBY);
        game.setGameAnimeIds(Set.of(new GameAnime(10L)));
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(gamePlayerRepository.countByGameId(42L)).thenReturn(1L);
        when(animeRepository.findByIdIn(List.of(10L))).thenReturn(List.of(new Anime(10L, "Naruto")));
        when(openingRepository.findByAnimeIdIn(List.of(10L))).thenReturn(List.of(new Opening(20L, 10L, "opening-url")));

        // Act
        gameService.startGame(42L, "host");

        // Assert
        verify(roundService).generateRounds(42L, List.of(10L));
        verify(roundService).activateFirstRound(42L);
        assertThat(game.getGameState()).isEqualTo(GameState.IN_PROGRESS);
        verify(gameRepository).save(game);
    }

    @Test
    void startGame_rejectsLobbyWhenNoPlayersHaveJoined() {
        // Arrange
        when(userRepository.findByUsername("host")).thenReturn(Optional.of(new User(1L, "host", "encoded")));
        Game game = new Game();
        game.setId(42L);
        game.setHostId(1L);
        game.setGameState(GameState.LOBBY);
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(gamePlayerRepository.countByGameId(42L)).thenReturn(0L);

        // Act
        Throwable thrown = catchThrowable(() -> gameService.startGame(42L, "host"));

        // Assert
        assertThat(thrown)
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("At least one player must join");
        verify(roundService, never()).generateRounds(any(), any());
        verify(roundService, never()).activateFirstRound(any());
    }

    @Test
    void startGame_rejectsNonHost() {
        // Arrange
        when(userRepository.findByUsername("player")).thenReturn(Optional.of(new User(2L, "player", "encoded")));
        Game game = new Game();
        game.setId(42L);
        game.setHostId(1L);
        game.setGameState(GameState.LOBBY);
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));

        // Act
        Throwable thrown = catchThrowable(() -> gameService.startGame(42L, "player"));

        // Assert
        assertThat(thrown)
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Only host can start the game");
    }

    @Test
    void advanceRound_rejectsNonHost() {
        // Arrange
        when(userRepository.findByUsername("player")).thenReturn(Optional.of(new User(2L, "player", "encoded")));
        Game game = new Game();
        game.setId(42L);
        game.setHostId(1L);
        game.setGameState(GameState.IN_PROGRESS);
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));

        // Act
        Throwable thrown = catchThrowable(() -> gameService.advanceRound(42L, "player"));

        // Assert
        assertThat(thrown)
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Only host can advance rounds");
    }

    @Test
    void advanceRound_rejectsGameThatIsNotInProgress() {
        // Arrange
        when(userRepository.findByUsername("host")).thenReturn(Optional.of(new User(1L, "host", "encoded")));
        Game game = new Game();
        game.setId(42L);
        game.setHostId(1L);
        game.setGameState(GameState.LOBBY);
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));

        // Act
        Throwable thrown = catchThrowable(() -> gameService.advanceRound(42L, "host"));

        // Assert
        assertThat(thrown)
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Game is not in progress");
    }

    @Test
    void advanceRound_delegatesToRoundServiceForHost() {
        // Arrange
        when(userRepository.findByUsername("host")).thenReturn(Optional.of(new User(1L, "host", "encoded")));
        Game game = new Game();
        game.setId(42L);
        game.setHostId(1L);
        game.setGameState(GameState.IN_PROGRESS);
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));

        // Act
        gameService.advanceRound(42L, "host");

        // Assert
        verify(roundService).advanceToNextRoundOrFinish(42L);
    }

    @Test
    void forceCloseRound_rejectsNonHost() {
        // Arrange
        when(userRepository.findByUsername("player")).thenReturn(Optional.of(new User(2L, "player", "encoded")));
        Game game = new Game();
        game.setId(42L);
        game.setHostId(1L);
        game.setGameState(GameState.IN_PROGRESS);
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));

        // Act
        Throwable thrown = catchThrowable(() -> gameService.forceCloseRound(42L, "player"));

        // Assert
        assertThat(thrown)
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Only host can close the round");
    }

    @Test
    void forceCloseRound_delegatesToRoundServiceForHost() {
        // Arrange
        when(userRepository.findByUsername("host")).thenReturn(Optional.of(new User(1L, "host", "encoded")));
        Game game = new Game();
        game.setId(42L);
        game.setHostId(1L);
        game.setGameState(GameState.IN_PROGRESS);
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));

        // Act
        gameService.forceCloseRound(42L, "host");

        // Assert
        verify(roundService).forceCloseActiveRound(42L);
    }

    @Test
    void getRoundAnswerStatuses_returnsEveryPlayersAnswerStateForActiveRound() {
        // Arrange
        Round round = Round.builder().id(12L).gameId(42L).roundNumber(1).status(RoundStatus.ACTIVE).build();
        when(gameRepository.findById(42L)).thenReturn(Optional.of(hostGame()));
        when(userRepository.findByUsername("host")).thenReturn(Optional.of(new User(1L, "host", "encoded")));
        when(roundService.getActiveOrMostRecentlyClosedRound(42L)).thenReturn(round);
        when(gamePlayerRepository.findByGameIdOrderByScoreDesc(42L)).thenReturn(List.of(
                new GamePlayer(1L, 42L, 2L, 100), new GamePlayer(2L, 42L, 3L, 0)));
        when(userRepository.findAllById(List.of(2L, 3L))).thenReturn(List.of(
                new User(2L, "player1", "encoded"), new User(3L, "player2", "encoded")));
        when(roundAnswerRepository.existsByRoundIdAndUserId(12L, 2L)).thenReturn(true);
        when(roundAnswerRepository.existsByRoundIdAndUserId(12L, 3L)).thenReturn(false);

        // Act
        var result = gameService.getRoundAnswerStatuses(42L, "host");

        // Assert
        assertThat(result.activeRound()).isSameAs(round);
        assertThat(result.statuses()).extracting("username", "answered")
                .containsExactly(tuple("player1", true),
                        tuple("player2", false));
    }

    @Test
    void getRoundAnswerStatuses_returnsMostRecentlyClosedRoundWhenGameIsFinished() {
        // Arrange
        Round round = Round.builder().id(12L).gameId(42L).roundNumber(3).status(RoundStatus.CLOSED).build();
        when(gameRepository.findById(42L)).thenReturn(Optional.of(hostGame()));
        when(userRepository.findByUsername("host")).thenReturn(Optional.of(new User(1L, "host", "encoded")));
        when(roundService.getActiveOrMostRecentlyClosedRound(42L)).thenReturn(round);
        when(gamePlayerRepository.findByGameIdOrderByScoreDesc(42L)).thenReturn(List.of());
        when(userRepository.findAllById(List.of())).thenReturn(List.of());

        // Act
        var result = gameService.getRoundAnswerStatuses(42L, "host");

        // Assert
        assertThat(result.activeRound()).isSameAs(round);
        assertThat(result.statuses()).isEmpty();
    }

    @Test
    void getRoundAnswerStatuses_rejectsLobbyWithoutAnyRound() {
        // Arrange
        when(gameRepository.findById(42L)).thenReturn(Optional.of(hostGame()));
        when(userRepository.findByUsername("host")).thenReturn(Optional.of(new User(1L, "host", "encoded")));
        when(roundService.getActiveOrMostRecentlyClosedRound(42L))
                .thenThrow(new ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "Active round not found"));

        // Act
        Throwable thrown = catchThrowable(() -> gameService.getRoundAnswerStatuses(42L, "host"));

        // Assert
        assertThat(thrown).isInstanceOf(ResponseStatusException.class).hasMessageContaining("Active round not found");
    }

    @Test
    void getRoundAnswerStatuses_rejectsNonHost() {
        // Arrange
        when(gameRepository.findById(42L)).thenReturn(Optional.of(hostGame()));
        when(userRepository.findByUsername("player")).thenReturn(Optional.of(new User(2L, "player", "encoded")));

        // Act
        Throwable thrown = catchThrowable(() -> gameService.getRoundAnswerStatuses(42L, "player"));

        // Assert
        assertThat(thrown).isInstanceOf(ResponseStatusException.class).hasMessageContaining("Only host");
    }

    @Test
    void getRoundAnswerStatuses_rejectsMissingGame() {
        // Arrange
        when(gameRepository.findById(42L)).thenReturn(Optional.empty());

        // Act
        Throwable thrown = catchThrowable(() -> gameService.getRoundAnswerStatuses(42L, "host"));

        // Assert
        assertThat(thrown).isInstanceOf(ResponseStatusException.class).hasMessageContaining("Game not found");
    }

    @Test
    void leaderboard_returnsOrderedPlayersForHost() {
        // Arrange
        when(gameRepository.findById(42L)).thenReturn(Optional.of(hostGame()));
        when(userRepository.findByUsername("host")).thenReturn(Optional.of(new User(1L, "host", "encoded")));
        when(gamePlayerRepository.existsByGameIdAndUserId(42L, 1L)).thenReturn(false);
        when(gamePlayerRepository.findByGameIdOrderByScoreDesc(42L)).thenReturn(List.of(
                new GamePlayer(1L, 42L, 2L, 100), new GamePlayer(2L, 42L, 3L, 50)));
        when(userRepository.findAllById(List.of(2L, 3L))).thenReturn(List.of(
                new User(2L, "player1", "encoded"), new User(3L, "player2", "encoded")));

        // Act
        var result = gameService.leaderboard(42L, "host");

        // Assert
        assertThat(result).extracting("username", "score")
                .containsExactly(org.assertj.core.groups.Tuple.tuple("player1", 100),
                        org.assertj.core.groups.Tuple.tuple("player2", 50));
    }

    @Test
    void leaderboard_rejectsNonparticipant() {
        // Arrange
        when(gameRepository.findById(42L)).thenReturn(Optional.of(hostGame()));
        when(userRepository.findByUsername("outsider")).thenReturn(Optional.of(new User(9L, "outsider", "encoded")));
        when(gamePlayerRepository.existsByGameIdAndUserId(42L, 9L)).thenReturn(false);

        // Act
        Throwable thrown = catchThrowable(() -> gameService.leaderboard(42L, "outsider"));

        // Assert
        assertThat(thrown).isInstanceOf(ResponseStatusException.class).hasMessageContaining("not a participant");
    }

    @Test
    void leaderboard_returnsEmptyListWhenNoPlayersJoined() {
        // Arrange
        when(gameRepository.findById(42L)).thenReturn(Optional.of(hostGame()));
        when(userRepository.findByUsername("host")).thenReturn(Optional.of(new User(1L, "host", "encoded")));
        when(gamePlayerRepository.existsByGameIdAndUserId(42L, 1L)).thenReturn(false);
        when(gamePlayerRepository.findByGameIdOrderByScoreDesc(42L)).thenReturn(List.of());
        when(userRepository.findAllById(List.of())).thenReturn(List.of());

        // Act
        var result = gameService.leaderboard(42L, "host");

        // Assert
        assertThat(result).isEmpty();
    }

    @Test
    void getGameSnapshot_returnsGameAndPlayerCountForParticipant() {
        // Arrange
        Game game = hostGame();
        game.setGameCode("1234");
        game.setGameState(GameState.IN_PROGRESS);
        game.setMaxPlayers(4);
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(userRepository.findByUsername("player")).thenReturn(Optional.of(new User(2L, "player", "encoded")));
        when(gamePlayerRepository.existsByGameIdAndUserId(42L, 2L)).thenReturn(true);
        when(gamePlayerRepository.countByGameId(42L)).thenReturn(2L);

        // Act
        var result = gameService.getGameSnapshot(42L, "player");

        // Assert
        assertThat(result.gameCode()).isEqualTo("1234");
        assertThat(result.state()).isEqualTo(GameState.IN_PROGRESS);
        assertThat(result.maxPlayers()).isEqualTo(4);
        assertThat(result.joinedPlayers()).isEqualTo(2L);
    }

    @Test
    void getGameSnapshot_rejectsNonparticipant() {
        // Arrange
        when(gameRepository.findById(42L)).thenReturn(Optional.of(hostGame()));
        when(userRepository.findByUsername("outsider")).thenReturn(Optional.of(new User(9L, "outsider", "encoded")));
        when(gamePlayerRepository.existsByGameIdAndUserId(42L, 9L)).thenReturn(false);

        // Act
        Throwable thrown = catchThrowable(() -> gameService.getGameSnapshot(42L, "outsider"));

        // Assert
        assertThat(thrown).isInstanceOf(ResponseStatusException.class).hasMessageContaining("not a participant");
    }

    @Test
    void getGameSnapshot_rejectsMissingGame() {
        // Arrange
        when(gameRepository.findById(42L)).thenReturn(Optional.empty());

        // Act
        Throwable thrown = catchThrowable(() -> gameService.getGameSnapshot(42L, "host"));

        // Assert
        assertThat(thrown).isInstanceOf(ResponseStatusException.class).hasMessageContaining("Game not found");
    }

    private Game hostGame() {
        Game game = new Game();
        game.setId(42L);
        game.setHostId(1L);
        game.setGameState(GameState.LOBBY);
        return game;
    }

    @Test
    void getCurrentRound_returnsRoundDetailsAndAnswerStatus() {
        // Arrange
        LocalDateTime startedAt = LocalDateTime.of(2025, 1, 1, 12, 0);
        Round activeRound = Round.builder()
                .id(12L)
                .gameId(42L)
                .roundNumber(2)
                .openingId(20L)
                .points(100)
                .durationSec(30)
                .status(RoundStatus.ACTIVE)
                .startedAt(startedAt)
                .build();
        when(roundService.getActiveRound(42L)).thenReturn(activeRound);
        when(userRepository.findByUsername("player")).thenReturn(Optional.of(new User(2L, "player", "encoded")));
        when(gamePlayerRepository.existsByGameIdAndUserId(42L, 2L)).thenReturn(true);
        when(openingRepository.findById(20L)).thenReturn(Optional.of(new Opening(20L, 10L, "opening-url")));
        when(roundAnswerRepository.existsByRoundIdAndUserId(12L, 2L)).thenReturn(true);

        // Act
        var result = gameService.getCurrentRound(42L, "player");

        // Assert
        assertThat(result.roundId()).isEqualTo(12L);
        assertThat(result.roundNumber()).isEqualTo(2);
        assertThat(result.status()).isEqualTo(RoundStatus.ACTIVE);
        assertThat(result.points()).isEqualTo(100);
        assertThat(result.endsAt()).isEqualTo(startedAt.plusSeconds(30));
        assertThat(result.openingUrl()).isEqualTo("opening-url");
        assertThat(result.answerSubmitted()).isTrue();
    }

}
