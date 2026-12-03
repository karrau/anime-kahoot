package ee.taltech.icd0011.anime_guesser.service;

import ee.taltech.icd0011.anime_guesser.constants.GameState;
import ee.taltech.icd0011.anime_guesser.dto.CreateGameRequest;
import ee.taltech.icd0011.anime_guesser.dto.CreateGameResponse;
import ee.taltech.icd0011.anime_guesser.model.Game;
import ee.taltech.icd0011.anime_guesser.model.GamePlayer;
import ee.taltech.icd0011.anime_guesser.model.User;
import ee.taltech.icd0011.anime_guesser.repository.AnimeRepository;
import ee.taltech.icd0011.anime_guesser.repository.GameRepository;
import ee.taltech.icd0011.anime_guesser.repository.GamePlayerRepository;
import ee.taltech.icd0011.anime_guesser.repository.OpeningRepository;
import ee.taltech.icd0011.anime_guesser.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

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
    private final RoundService roundService;


    public GameService(
            GameRepository gameRepository,
            AnimeRepository animeRepository,
            OpeningRepository openingRepository,
            UserRepository userRepository,
            GamePlayerRepository gamePlayerRepository,
            RoundService roundService
    ) {
        this.gameRepository = gameRepository;
        this.animeRepository = animeRepository;
        this.openingRepository = openingRepository;
        this.userRepository = userRepository;
        this.gamePlayerRepository = gamePlayerRepository;
        this.roundService = roundService;
    }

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

        Game savedGame = gameRepository.save(game);


        return new CreateGameResponse(savedGame.getId(), savedGame.getMaxPlayers(), request.animeIds().size(), savedGame.getGameCode(), savedGame.getGameState());
    }

    @Transactional
    public void joinGame(String gameCode, String username) {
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
    }

    @Transactional
    public void startGame(Long gameId, List<Long> animeIds, String username) {
        Game game = getGameById(gameId);
        User caller = findUserByUsername(username);

        if (!caller.getId().equals(game.getHostId())) {
            throw new ResponseStatusException(FORBIDDEN, "Only host can start the game");
        }
        if (game.getGameState() != GameState.LOBBY) {
            throw new ResponseStatusException(CONFLICT, "Only lobby game can be started");
        }

        validateAnimeSelection(animeIds);
        roundService.generateRounds(game.getId(), animeIds);
        roundService.activateFirstRound(game.getId());

        game.setGameState(GameState.IN_PROGRESS);
        game.setStartedAt(LocalDateTime.now());
        gameRepository.save(game);
    }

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
    }

    public List<GamePlayer> leaderboard(Long gameId) {
        return gamePlayerRepository.findByGameIdOrderByScoreDesc(gameId);
    }

    public Game getGameById(Long gameId) {
        return gameRepository.findById(gameId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Game not found"));
    }

    private User findUserByUsername(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "User not found"));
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
