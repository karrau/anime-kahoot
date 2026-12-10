package ee.taltech.icd0011.anime_guesser.service;

import ee.taltech.icd0011.anime_guesser.constants.GameState;
import ee.taltech.icd0011.anime_guesser.constants.RoundStatus;
import ee.taltech.icd0011.anime_guesser.dto.CurrentRoundResponse;
import ee.taltech.icd0011.anime_guesser.dto.CreateGameRequest;
import ee.taltech.icd0011.anime_guesser.dto.CreateGameResponse;
import ee.taltech.icd0011.anime_guesser.dto.GameSnapshotResponse;
import ee.taltech.icd0011.anime_guesser.dto.JoinGameResponse;
import ee.taltech.icd0011.anime_guesser.model.Game;
import ee.taltech.icd0011.anime_guesser.model.GameAnime;
import ee.taltech.icd0011.anime_guesser.model.GamePlayer;
import ee.taltech.icd0011.anime_guesser.model.Opening;
import ee.taltech.icd0011.anime_guesser.model.Round;
import ee.taltech.icd0011.anime_guesser.model.User;
import ee.taltech.icd0011.anime_guesser.repository.AnimeRepository;
import ee.taltech.icd0011.anime_guesser.repository.GameRepository;
import ee.taltech.icd0011.anime_guesser.repository.GamePlayerRepository;
import ee.taltech.icd0011.anime_guesser.repository.OpeningRepository;
import ee.taltech.icd0011.anime_guesser.repository.RoundAnswerRepository;
import ee.taltech.icd0011.anime_guesser.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Slf4j
@Service
public class GameService {

    private final GameRepository gameRepository;
    private final AnimeRepository animeRepository;
    private final OpeningRepository openingRepository;
    private final UserRepository userRepository;
    private final GamePlayerRepository gamePlayerRepository;
    private final RoundAnswerRepository roundAnswerRepository;
    private final RoundService roundService;


    public GameService(
            GameRepository gameRepository,
            AnimeRepository animeRepository,
            OpeningRepository openingRepository,
            UserRepository userRepository,
            GamePlayerRepository gamePlayerRepository,
            RoundAnswerRepository roundAnswerRepository,
            RoundService roundService
    ) {
        this.gameRepository = gameRepository;
        this.animeRepository = animeRepository;
        this.openingRepository = openingRepository;
        this.userRepository = userRepository;
        this.gamePlayerRepository = gamePlayerRepository;
        this.roundAnswerRepository = roundAnswerRepository;
        this.roundService = roundService;
    }

    /** Creates a lobby for the named host using the selected anime IDs. */
    @Transactional
    public CreateGameResponse createGame(CreateGameRequest request, String username) {
        User host = findUserByUsername(username);
        validateAnimeSelection(request.animeIds());

        Game game = new Game();
        game.setHostId(host.getId());
        game.setGameCode(createUniqueGameCode());
        game.setGameState(GameState.LOBBY);
        game.setMaxPlayers(request.maxPlayers());
        game.setCreatedAt(LocalDateTime.now());

        Set<GameAnime> gameAnimes = request.animeIds().stream()
                .map(GameAnime::new)
                .collect(Collectors.toSet());
        game.setGameAnimeIds(gameAnimes);

       Game savedGame = gameRepository.save(game);

       log.info("Game created gameId={} hostId={} gameCode={} animeCount={}",
               savedGame.getId(), host.getId(), savedGame.getGameCode(), request.animeIds().size());

       return new CreateGameResponse(savedGame.getId(), savedGame.getMaxPlayers(), request.animeIds().size(), savedGame.getGameCode(), savedGame.getGameState());
    }

    /** Adds a user to an available lobby identified by its join code. */
    @Transactional
    public JoinGameResponse joinGame(String gameCode, String username) {
        Game game = gameRepository.findByGameCode(gameCode)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Game not found"));

        if (game.getGameState() != GameState.LOBBY) {
            throw new ResponseStatusException(CONFLICT, "Only lobby games can be joined");
        }


        long playerCount = gamePlayerRepository.countByGameId(game.getId());
        if (playerCount >= game.getMaxPlayers()) {
            throw new ResponseStatusException(CONFLICT, "Game is full");
        }

        User user = findUserByUsername(username);

        if (Objects.equals(user.getId(), game.getHostId())) {
            throw new ResponseStatusException(CONFLICT, "Host can't join the game");
        }

        if (gamePlayerRepository.existsByGameIdAndUserId(game.getId(), user.getId())) {
            throw new ResponseStatusException(CONFLICT, "User has already joined this game");
        }

         GamePlayer gamePlayer = new GamePlayer();
        gamePlayer.setGameId(game.getId());
        gamePlayer.setUserId(user.getId());
        gamePlayer.setScore(0);
        gamePlayer.setJoinedAt(LocalDateTime.now());
        gamePlayerRepository.save(gamePlayer);

        log.info("Player joined gameId={} userId={} gameCode={}", game.getId(), user.getId(), game.getGameCode());

        return new JoinGameResponse(game.getId(), game.getGameCode(), game.getGameState());
    }

    /** Starts a lobby and activates its first round; only its host may do so. */
    @Transactional
    public void startGame(Long gameId, String username) {
        Game game = getGameById(gameId);
        User caller = findUserByUsername(username);

        if (!caller.getId().equals(game.getHostId())) {
            throw new ResponseStatusException(FORBIDDEN, "Only host can start the game");
        }
        if (game.getGameState() != GameState.LOBBY) {
            throw new ResponseStatusException(CONFLICT, "Only lobby game can be started");
        }

        List<Long> animeIds = game.getGameAnimeIds().stream()
                .map(GameAnime::getAnimeId)
                .toList();

        validateAnimeSelection(animeIds);
        roundService.generateRounds(game.getId(), animeIds);
        roundService.activateFirstRound(game.getId());

        game.setGameState(GameState.IN_PROGRESS);
        game.setStartedAt(LocalDateTime.now());
        gameRepository.save(game);

        log.info("Game started gameId={} hostId={}", gameId, caller.getId());
    }

    /** Advances the game after the current round; only its host may do so. */
    @Transactional
    public void advanceRound(Long gameId, String username) {
        Game game = getGameById(gameId);
        User caller = findUserByUsername(username);

        if (!caller.getId().equals(game.getHostId())) {
            throw new ResponseStatusException(FORBIDDEN, "Only host can advance rounds");
        }
        if (game.getGameState() != GameState.IN_PROGRESS) {
            throw new ResponseStatusException(CONFLICT, "Game is not in progress");
        }

        roundService.advanceToNextRoundOrFinish(gameId);
        log.debug("Round advanced gameId={} by userId={}", gameId, caller.getId());
    }

    /** Returns participants ordered by score after confirming the user's game access. */
    public List<GamePlayer> leaderboard(Long gameId, String username) {
        requireGameAccess(gameId, username);
        return gamePlayerRepository.findByGameIdOrderByScoreDesc(gameId);
    }

    /** Builds a game progress snapshot for an authorized participant. */
    public GameSnapshotResponse getGameSnapshot(Long gameId, String username) {
        Game game = getGameById(gameId);
        requireGameAccess(gameId, username);
        List<Round> rounds = roundService.getRoundsByGameId(gameId);

        int totalRounds = rounds.size();
        Optional<Round> activeRound = rounds.stream()
                .filter(round -> round.getStatus() == RoundStatus.ACTIVE)
                .findFirst();


        Integer currentRoundNumber = getCurrentRoundNumber(activeRound, rounds);

        return new GameSnapshotResponse(
                game.getId(),
                game.getGameCode(),
                game.getGameState(),
                game.getHostId(),
                game.getMaxPlayers(),
                gamePlayerRepository.countByGameId(gameId),
                totalRounds,
                currentRoundNumber,
                activeRound.isPresent(),
                game.getCreatedAt(),
                game.getStartedAt(),
                game.getFinishedAt()
        );
    }

    private static @Nullable Integer getCurrentRoundNumber(Optional<Round> activeRound, List<Round> rounds) {
        Integer currentRoundNumber = null;

        if (activeRound.isPresent()) {
            currentRoundNumber = activeRound.get().getRoundNumber();
        } else {
            for (Round round : rounds) {
                if (round.getStatus() == RoundStatus.CLOSED) {
                    Integer roundNumber = round.getRoundNumber();

                    if (currentRoundNumber == null || roundNumber > currentRoundNumber) {
                        currentRoundNumber = roundNumber;
                    }
                }
            }
        }
        return currentRoundNumber;
    }

    /** Returns current-round details and answer status for an authorized participant. */
    public CurrentRoundResponse getCurrentRound(Long gameId, String username) {
        Round round = roundService.getActiveRound(gameId);
        User user = findUserByUsername(username);
        Opening opening = openingRepository.findById(round.getOpeningId())
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Opening not found"));

        LocalDateTime endsAt = round.getStartedAt() == null
                ? null
                : round.getStartedAt().plusSeconds(round.getDurationSec());

        boolean answerSubmitted = roundAnswerRepository.existsByRoundIdAndUserId(round.getId(), user.getId());

        return new CurrentRoundResponse(
                round.getId(),
                round.getRoundNumber(),
                round.getStatus(),
                round.getPoints(),
                round.getDurationSec(),
                round.getStartedAt(),
                round.getEndedAt(),
                endsAt,
                round.getAnimeId(),
                round.getOpeningId(),
                opening.getUrl(),
                answerSubmitted
        );
    }

    /** Loads a game by ID, raising 404 when it does not exist. */
    public Game getGameById(Long gameId) {
        return gameRepository.findById(gameId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Game not found"));
    }

    private User findUserByUsername(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "User not found"));
    }

    private void requireGameAccess(Long gameId, String username) {
        Game game = getGameById(gameId);
        User user = findUserByUsername(username);

        boolean isHost = user.getId().equals(game.getHostId());
        boolean isPlayer =
                gamePlayerRepository.existsByGameIdAndUserId(game.getId(), user.getId());

        if (!isHost && !isPlayer) {
            throw new ResponseStatusException(
                    FORBIDDEN, "User is not a participant in this game");
        }
    }

    private void validateAnimeSelection(List<Long> animeIds) {
        if (animeIds == null || animeIds.isEmpty()) {
            throw new ResponseStatusException(BAD_REQUEST, "Anime list cannot be empty");
        }

        List<Long> uniqueAnimeIds = animeIds.stream().distinct().toList();
        if (animeRepository.findByIdIn(uniqueAnimeIds).size() != uniqueAnimeIds.size()) {
            throw new ResponseStatusException(BAD_REQUEST, "One or more anime IDs are invalid");
        }
        if (openingRepository.findByAnimeIdIn(uniqueAnimeIds).size() != uniqueAnimeIds.size()) {
            throw new ResponseStatusException(BAD_REQUEST, "Every anime must have an opening");
        }
    }

    private String createUniqueGameCode() {
        String code;
        do {
            code = String.valueOf(ThreadLocalRandom.current().nextInt(1000, 10000));
        } while (gameRepository.existsByGameCode(code));
        return code;
    }
}
