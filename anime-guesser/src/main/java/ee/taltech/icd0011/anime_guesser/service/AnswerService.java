package ee.taltech.icd0011.anime_guesser.service;

import ee.taltech.icd0011.anime_guesser.constants.GameState;
import ee.taltech.icd0011.anime_guesser.model.Anime;
import ee.taltech.icd0011.anime_guesser.model.Game;
import ee.taltech.icd0011.anime_guesser.model.GamePlayer;
import ee.taltech.icd0011.anime_guesser.model.Round;
import ee.taltech.icd0011.anime_guesser.model.RoundAnswer;
import ee.taltech.icd0011.anime_guesser.model.User;
import ee.taltech.icd0011.anime_guesser.repository.AnimeRepository;
import ee.taltech.icd0011.anime_guesser.repository.GamePlayerRepository;
import ee.taltech.icd0011.anime_guesser.repository.RoundAnswerRepository;
import ee.taltech.icd0011.anime_guesser.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;


import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Slf4j
@Service
public class AnswerService {

    private final GameService gameService;
    private final RoundService roundService;
    private final UserRepository userRepository;
    private final AnimeRepository animeRepository;
    private final GamePlayerRepository gamePlayerRepository;
    private final RoundAnswerRepository roundAnswerRepository;


    public AnswerService(
            GameService gameService,
            RoundService roundService,
            UserRepository userRepository,
            AnimeRepository animeRepository,
            GamePlayerRepository gamePlayerRepository,
            RoundAnswerRepository roundAnswerRepository
    ) {
        this.gameService = gameService;
        this.roundService = roundService;
        this.userRepository = userRepository;
        this.animeRepository = animeRepository;
        this.gamePlayerRepository = gamePlayerRepository;
        this.roundAnswerRepository = roundAnswerRepository;
    }


    /** Evaluates and stores a player's answer, awarding points when it matches the active anime. */
    @Transactional
    public RoundAnswer submitAnswer(Long gameId, String username, String answerText) {

        Game game = gameService.getGameById(gameId);
        if (game.getGameState() != GameState.IN_PROGRESS) {
            throw new ResponseStatusException(CONFLICT, "Game is not in progress");
        }

        User user = findUser(username);

        GamePlayer gamePlayer = findGamePlayer(gameId, user.getId());

        Round activeRound;
        try {
            activeRound = roundService.getActiveRound(gameId);
        } catch (ResponseStatusException ex) {
            if (ex.getStatusCode().value() == 404) {
                throw new ResponseStatusException(CONFLICT, "Round is not accepting answers");
            }
            throw ex;
        }

        LocalDateTime now = LocalDateTime.now();

        if (activeRound.getStartedAt() == null) {
            throw new ResponseStatusException(CONFLICT, "Round has not started");
        }
        LocalDateTime deadline = activeRound.getStartedAt().plusSeconds(activeRound.getDurationSec());
        if (now.isAfter(deadline)) {
            throw new ResponseStatusException(CONFLICT, "Round has ended");
        }

        if (roundAnswerRepository.existsByRoundIdAndUserId(activeRound.getId(), user.getId())) {
            throw new ResponseStatusException(CONFLICT, "Player has already answered this round");
        }

        Anime anime = animeRepository.findById(activeRound.getAnimeId())
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Anime not found"));


        String normalizedAnswer = normalize(answerText);
        String normalizedCorrectAnswer = normalize(anime.getAnimeName());

        boolean isCorrect = normalizedAnswer.equals(normalizedCorrectAnswer);
        int awardedPoints = isCorrect ? activeRound.getPoints() : 0;

        RoundAnswer roundAnswer = RoundAnswer.builder()
                .roundId(activeRound.getId())
                .userId(user.getId())
                .isCorrect(isCorrect)
                .awardedPoints(awardedPoints)
                .build();

        RoundAnswer savedAnswer = roundAnswerRepository.save(roundAnswer);

        if (isCorrect) {
            updatePlayerScore(gamePlayer, awardedPoints);
        }

        roundService.closeRoundIfEligible(gameId);
        log.info("Answer submitted gameId={} roundId={} userId={} correct={} points={}",
                gameId, activeRound.getId(), user.getId(), isCorrect, awardedPoints);
        return savedAnswer;
    }


    private User findUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "User not found"));
    }

    private GamePlayer findGamePlayer(Long gameId, Long userId) {
        return gamePlayerRepository.findByGameIdAndUserId(gameId, userId)
                .orElseThrow(() -> new ResponseStatusException(FORBIDDEN, "User is not in this game"));
    }

    private void updatePlayerScore(GamePlayer gamePlayer, int awardedPoints){
        gamePlayer.setScore(gamePlayer.getScore() + awardedPoints);
        gamePlayerRepository.save(gamePlayer);

    }

    private String normalize(String input) {
        if (input == null) {
            return "";
        }
        return input
                .toLowerCase()
                .replaceAll("[^a-z0-9\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }
}
