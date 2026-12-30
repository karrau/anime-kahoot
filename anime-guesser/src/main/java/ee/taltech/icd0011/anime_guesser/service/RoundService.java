package ee.taltech.icd0011.anime_guesser.service;

import ee.taltech.icd0011.anime_guesser.constants.RoundStatus;
import ee.taltech.icd0011.anime_guesser.model.Opening;
import ee.taltech.icd0011.anime_guesser.model.Round;
import ee.taltech.icd0011.anime_guesser.repository.GamePlayerRepository;
import ee.taltech.icd0011.anime_guesser.repository.GameRepository;
import ee.taltech.icd0011.anime_guesser.repository.OpeningRepository;
import ee.taltech.icd0011.anime_guesser.repository.RoundAnswerRepository;
import ee.taltech.icd0011.anime_guesser.repository.RoundRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Slf4j
@Service
public class RoundService {

    private static final int DEFAULT_POINTS = 100;
    private final int defaultDurationSec;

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
            GameRepository gameRepository,
            @Value("${game.round.duration-sec}") int defaultDurationSec
    ) {
        this.roundRepository = roundRepository;
        this.openingRepository = openingRepository;
        this.roundAnswerRepository = roundAnswerRepository;
        this.gamePlayerRepository = gamePlayerRepository;
        this.gameRepository = gameRepository;
        this.defaultDurationSec = defaultDurationSec;
    }

    /** Creates a randomized round for a game for each selected anime.
     * Transactional because if something fails everything gets discarded */
    @Transactional
    public void generateRounds(Long gameId, List<Long> animeIds) {

        List<Long> shuffledAnimeIds = new ArrayList<>();
        for (Long id : animeIds) {
            if (!shuffledAnimeIds.contains(id)) {
                shuffledAnimeIds.add(id);
            }
        }
        Collections.shuffle(shuffledAnimeIds);

        List<Opening> openings = openingRepository.findByAnimeIdIn(shuffledAnimeIds);
        Map<Long, Opening> openingByAnime = new HashMap<>();
        for (Opening o : openings) {
            openingByAnime.put(o.getAnimeId(), o);
        }

        for (int i = 0; i < shuffledAnimeIds.size(); i++) {
            Long animeId = shuffledAnimeIds.get(i);
            Opening opening = openingByAnime.get(animeId);
            if (opening == null) {
                log.warn("Opening missing for animeId={} gameId={}", animeId, gameId);
                throw new ResponseStatusException(BAD_REQUEST, "Opening missing for anime " + animeId);
            }

            Round round = Round.builder()
                    .gameId(gameId)
                    .roundNumber(i + 1)
                    .animeId(animeId)
                    .openingId(opening.getId())
                    .points(DEFAULT_POINTS)
                    .durationSec(defaultDurationSec)
                    .status(RoundStatus.PENDING)
                    .build();
            roundRepository.save(round);
        }
        log.info("Rounds generated gameId={} count={}", gameId, shuffledAnimeIds.size());
    }

    /** Activates the first generated round for a game. */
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

    /** Activates the next pending round, or marks the game finished when none remain. */
    @Transactional
    public void advanceToNextRoundOrFinish(Long gameId) {
        Optional<Round> activeRoundOpt = roundRepository.findByGameIdAndStatus(gameId, RoundStatus.ACTIVE);
        if (activeRoundOpt.isPresent()) {
            throw new ResponseStatusException(CONFLICT, "Current round must be closed before next round");
        }

        Optional<Round> nextPendingRoundOpt = roundRepository.findFirstPendingRound(gameId);
        if (nextPendingRoundOpt.isPresent()) {
            Round nextPendingRound = nextPendingRoundOpt.get();
            int activatedRows = roundRepository.activatePendingRound(nextPendingRound.getId(), LocalDateTime.now());
            if (activatedRows == 0) {
                throw new ResponseStatusException(CONFLICT, "Next round could not be activated");
            }
            return;
        }

        int finishedRows = gameRepository.finishGameIfInProgress(gameId);
        if (finishedRows == 0) {
            throw new ResponseStatusException(CONFLICT, "Game is not in progress");
        }
    }

    /** Closes active rounds whose time limit has elapsed by checking every second for round that have expired **/
    @Scheduled(fixedDelayString = "${game.round.auto-close-interval-ms:1000}")
    @Transactional
    public void closeExpiredRounds() {
        LocalDateTime now = LocalDateTime.now();
        List<Round> expiredRounds = roundRepository.findExpiredActiveRounds(now);
        for (Round expiredRound : expiredRounds) {
            roundRepository.closeRoundIfActive(expiredRound.getId());
        }
    }



    /** Returns the game's active round, or raises 404 if none is active. */
    public Round getActiveRound(Long gameId) {
        return roundRepository.findByGameIdAndStatus(gameId, RoundStatus.ACTIVE)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Active round not found"));
    }

    /** Returns the active round, or the most recently closed round while the host is between rounds. */
    public Round getActiveOrMostRecentlyClosedRound(Long gameId) {
        Optional<Round> activeRound = roundRepository.findByGameIdAndStatus(gameId, RoundStatus.ACTIVE);
        if (activeRound.isPresent()) {
            return activeRound.get();
        }

        List<Round> rounds = roundRepository.findByGameIdOrderByRoundNumberAsc(gameId);
        return rounds.reversed().stream()
                .filter(round -> round.getStatus() == RoundStatus.CLOSED)
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Active round not found"));
    }

    /** Closes the active round when every player has answered or its timer has expired. */
    @Transactional
    public boolean closeRoundIfEligible(Long gameId) {
        Round activeRound = roundRepository.findByGameIdAndStatus(gameId, RoundStatus.ACTIVE)
                .orElse(null);

        if (activeRound == null) {
            return false;
        }

        if (!isRoundClosable(activeRound, gameId)) {
            return false;
        }

        return closeRound(activeRound);
    }

    /** Force-closes the active round, regardless of participant answers or timer. */
    @Transactional
    public void forceCloseActiveRound(Long gameId) {
        Round activeRound = roundRepository.findByGameIdAndStatus(gameId, RoundStatus.ACTIVE)
                .orElseThrow(() -> new ResponseStatusException(CONFLICT, "No active round to close"));
        if (!closeRound(activeRound)) {
            throw new ResponseStatusException(CONFLICT, "Active round could not be closed");
        }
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

    private boolean closeRound(Round round) {
        return roundRepository.closeRoundIfActive(round.getId()) > 0;
    }
}
