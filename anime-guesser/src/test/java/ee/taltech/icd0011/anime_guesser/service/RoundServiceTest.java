package ee.taltech.icd0011.anime_guesser.service;

import ee.taltech.icd0011.anime_guesser.constants.RoundStatus;
import ee.taltech.icd0011.anime_guesser.model.Opening;
import ee.taltech.icd0011.anime_guesser.model.Round;
import ee.taltech.icd0011.anime_guesser.repository.GamePlayerRepository;
import ee.taltech.icd0011.anime_guesser.repository.GameRepository;
import ee.taltech.icd0011.anime_guesser.repository.OpeningRepository;
import ee.taltech.icd0011.anime_guesser.repository.RoundAnswerRepository;
import ee.taltech.icd0011.anime_guesser.repository.RoundRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.anyList;

@ExtendWith(MockitoExtension.class)
class RoundServiceTest {

    @Mock private RoundRepository roundRepository;
    @Mock private OpeningRepository openingRepository;
    @Mock private RoundAnswerRepository roundAnswerRepository;
    @Mock private GamePlayerRepository gamePlayerRepository;
    @Mock private GameRepository gameRepository;

    private RoundService roundService;

    @BeforeEach
    void setUp() {
        roundService = new RoundService(roundRepository, openingRepository, roundAnswerRepository,
                gamePlayerRepository, gameRepository, 45);
    }

    @Test
    void generateRounds_createsPendingRoundsWithConfiguredDuration() {
        when(openingRepository.findByAnimeIdIn(anyList()))
                .thenReturn(List.of(new Opening(11L, 1L, "u1"), new Opening(22L, 2L, "u2")));

        roundService.generateRounds(7L, List.of(1L, 2L));

        ArgumentCaptor<Round> captor = ArgumentCaptor.forClass(Round.class);
        verify(roundRepository, org.mockito.Mockito.times(2)).save(captor.capture());
        assertThat(captor.getAllValues()).extracting(Round::getGameId).containsOnly(7L);
        assertThat(captor.getAllValues()).extracting(Round::getRoundNumber).containsExactlyInAnyOrder(1, 2);
        assertThat(captor.getAllValues()).extracting(Round::getAnimeId).containsExactlyInAnyOrder(1L, 2L);
        assertThat(captor.getAllValues()).extracting(Round::getOpeningId).containsExactlyInAnyOrder(11L, 22L);
        assertThat(captor.getAllValues()).extracting(Round::getDurationSec).containsOnly(45);
        assertThat(captor.getAllValues()).extracting(Round::getStatus).containsOnly(RoundStatus.PENDING);
    }

    @Test
    void generateRounds_rejectsAnimeWithoutOpening() {
        when(openingRepository.findByAnimeIdIn(List.of(1L))).thenReturn(List.of());

        assertThatThrownBy(() -> roundService.generateRounds(7L, List.of(1L)))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Opening missing for anime 1");
    }

    @Test
    void activateFirstRound_marksFirstRoundActive() {
        Round first = Round.builder().id(1L).roundNumber(1).status(RoundStatus.PENDING).build();
        when(roundRepository.findByGameIdOrderByRoundNumberAsc(7L)).thenReturn(List.of(first));

        roundService.activateFirstRound(7L);

        assertThat(first.getStatus()).isEqualTo(RoundStatus.ACTIVE);
        assertThat(first.getStartedAt()).isNotNull();
        verify(roundRepository).save(first);
    }

    @Test
    void activateFirstRound_rejectsGameWithoutRounds() {
        when(roundRepository.findByGameIdOrderByRoundNumberAsc(7L)).thenReturn(List.of());

        assertThatThrownBy(() -> roundService.activateFirstRound(7L))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("No rounds generated");
    }

    @Test
    void closeRoundIfEligible_closesRoundAfterAllPlayersAnswer() {
        Round active = Round.builder().id(3L).startedAt(LocalDateTime.now()).durationSec(30).build();
        when(roundRepository.findByGameIdAndStatus(7L, RoundStatus.ACTIVE)).thenReturn(Optional.of(active));
        when(gamePlayerRepository.countByGameId(7L)).thenReturn(2L);
        when(roundAnswerRepository.countByRoundId(3L)).thenReturn(2L);
        when(roundRepository.closeRoundIfActive(org.mockito.ArgumentMatchers.eq(3L), org.mockito.ArgumentMatchers.any())).thenReturn(1);

        assertThat(roundService.closeRoundIfEligible(7L)).isTrue();
        verify(roundRepository).closeRoundIfActive(org.mockito.ArgumentMatchers.eq(3L), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void closeRoundIfEligible_keepsRoundOpenWhilePlayersCanAnswer() {
        Round active = Round.builder().id(3L).startedAt(LocalDateTime.now()).durationSec(30).build();
        when(roundRepository.findByGameIdAndStatus(7L, RoundStatus.ACTIVE)).thenReturn(Optional.of(active));
        when(gamePlayerRepository.countByGameId(7L)).thenReturn(2L);
        when(roundAnswerRepository.countByRoundId(3L)).thenReturn(1L);

        assertThat(roundService.closeRoundIfEligible(7L)).isFalse();
    }

    @Test
    void advanceToNextRoundOrFinish_rejectsWhileRoundIsActive() {
        when(roundRepository.findByGameIdAndStatus(7L, RoundStatus.ACTIVE))
                .thenReturn(Optional.of(Round.builder().id(3L).build()));

        assertThatThrownBy(() -> roundService.advanceToNextRoundOrFinish(7L))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("must be closed");
    }

    @Test
    void advanceToNextRoundOrFinish_activatesPendingRound() {
        Round pending = Round.builder().id(4L).status(RoundStatus.PENDING).build();
        when(roundRepository.findByGameIdAndStatus(7L, RoundStatus.ACTIVE)).thenReturn(Optional.empty());
        when(roundRepository.findFirstPendingRound(7L)).thenReturn(Optional.of(pending));
        when(roundRepository.activatePendingRound(org.mockito.ArgumentMatchers.eq(4L), org.mockito.ArgumentMatchers.any())).thenReturn(1);

        roundService.advanceToNextRoundOrFinish(7L);

        verify(roundRepository).activatePendingRound(org.mockito.ArgumentMatchers.eq(4L), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void advanceToNextRoundOrFinish_finishesGameAfterLastRound() {
        when(roundRepository.findByGameIdAndStatus(7L, RoundStatus.ACTIVE)).thenReturn(Optional.empty());
        when(roundRepository.findFirstPendingRound(7L)).thenReturn(Optional.empty());
        when(gameRepository.finishGameIfInProgress(org.mockito.ArgumentMatchers.eq(7L), org.mockito.ArgumentMatchers.any())).thenReturn(1);

        roundService.advanceToNextRoundOrFinish(7L);

        verify(gameRepository).finishGameIfInProgress(org.mockito.ArgumentMatchers.eq(7L), org.mockito.ArgumentMatchers.any());
    }
}
