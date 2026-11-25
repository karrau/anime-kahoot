package ee.taltech.icd0011.anime_guesser.service;

import ee.taltech.icd0011.anime_guesser.constants.GameState;
import ee.taltech.icd0011.anime_guesser.constants.RoundStatus;
import ee.taltech.icd0011.anime_guesser.model.Game;
import ee.taltech.icd0011.anime_guesser.model.Opening;
import ee.taltech.icd0011.anime_guesser.model.Round;
import ee.taltech.icd0011.anime_guesser.repository.GamePlayerRepository;
import ee.taltech.icd0011.anime_guesser.repository.GameRepository;
import ee.taltech.icd0011.anime_guesser.repository.OpeningRepository;
import ee.taltech.icd0011.anime_guesser.repository.RoundAnswerRepository;
import ee.taltech.icd0011.anime_guesser.repository.RoundRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
public class RoundService {

    private static final int DEFAULT_POINTS = 100;
    private static final int DEFAULT_DURATION_SEC = 20;

    private final RoundRepository roundRepository;
    private final OpeningRepository openingRepository;
    private final RoundAnswerRepository roundAnswerRepository;
    private final GamePlayerRepository gamePlayerRepository;
    private final GameRepository gameRepository;

    public RoundService(
            RoundRepository roundRepository,
            OpeningRepository openingRepository,
            RoundAnswerRepository roundAnswerRepository,
            GamePlayerRepository gamePlayerRepository,
            GameRepository gameRepository
    ) {
        this.roundRepository = roundRepository;
        this.openingRepository = openingRepository;
        this.roundAnswerRepository = roundAnswerRepository;
        this.gamePlayerRepository = gamePlayerRepository;
        this.gameRepository = gameRepository;
    }

    @Transactional
    public void generateRounds(Long gameId, List<Long> animeIds) {
        List<Long> shuffledAnimeIds = animeIds.stream().distinct().collect(Collectors.toCollection(java.util.ArrayList::new));
        Collections.shuffle(shuffledAnimeIds);

        Map<Long, Opening> openingByAnime = openingRepository.findByAnimeIdIn(shuffledAnimeIds).stream()
                .collect(Collectors.toMap(Opening::getAnimeId, Function.identity()));

        for (int i = 0; i < shuffledAnimeIds.size(); i++) {
            Long animeId = shuffledAnimeIds.get(i);
            Opening opening = openingByAnime.get(animeId);
            if (opening == null) {
                throw new ResponseStatusException(BAD_REQUEST, "Opening missing for anime " + animeId);
            }

            Round round = Round.builder()
                    .gameId(gameId)
                    .roundNumber(i + 1)
                    .animeId(animeId)
                    .openingId(opening.getId())
                    .points(DEFAULT_POINTS)
                    .durationSec(DEFAULT_DURATION_SEC)
                    .status(RoundStatus.PENDING)
                    .build();
            roundRepository.save(round);
        }
    }

    @Transactional
    public void activateFirstRound(Long gameId) {
        List<Round> rounds = roundRepository.findByGameIdOrderByRoundNumberAsc(gameId);
        if (rounds.isEmpty()) {
            throw new ResponseStatusException(BAD_REQUEST, "No rounds generated for game");
        }

        Round first = rounds.getFirst();
        first.setStatus(RoundStatus.ACTIVE);
        first.setStartedAt(LocalDateTime.now());
        roundRepository.save(first);
    }

    public Round getActiveRound(Long gameId) {
        return roundRepository.findByGameIdAndStatus(gameId, RoundStatus.ACTIVE)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Active round not found"));
    }

    @Transactional
    public boolean closeRoundIfEligible(Long gameId) {
        Round activeRound = getActiveRound(gameId);
        if (!isRoundClosable(activeRound, gameId)) {
            return false;
        }

        closeRound(activeRound);
        openNextOrFinish(gameId, activeRound.getRoundNumber());
        return true;
    }

    private boolean isRoundClosable(Round round, Long gameId) {
        long playerCount = gamePlayerRepository.countByGameId(gameId);
        long answers = roundAnswerRepository.countByRoundId(round.getId());

        if (playerCount > 0 && answers >= playerCount) {
            return true;
        }

        if (round.getStartedAt() != null) {
            LocalDateTime roundEndTime = round.getStartedAt().plusSeconds(round.getDurationSec());
            if (LocalDateTime.now().isAfter(roundEndTime)) {
                return true;
            }
        }

        return false;
    }

    private void closeRound(Round round) {
        round.setStatus(RoundStatus.CLOSED);
        round.setEndedAt(LocalDateTime.now());
        roundRepository.save(round);
    }

    private void openNextOrFinish(Long gameId, Integer currentRoundNumber) {
        Optional<Round> nextRoundOpt = roundRepository.findNextRound(gameId, currentRoundNumber);

        if (nextRoundOpt.isPresent()) {
            Round nextRound = nextRoundOpt.get();
            nextRound.setStatus(RoundStatus.ACTIVE);
            nextRound.setStartedAt(LocalDateTime.now());
            roundRepository.save(nextRound);
            return;
        }

        Game game = gameRepository.findById(gameId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Game not found"));
        game.setGameState(GameState.FINISHED);
        game.setFinishedAt(LocalDateTime.now());
        gameRepository.save(game);
    }
}
