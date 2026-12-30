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
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
        // Arrange
        when(openingRepository.findByAnimeIdIn(anyList()))
                .thenReturn(List.of(new Opening(11L, 1L, "u1"), new Opening(22L, 2L, "u2")));

        // Act
        roundService.generateRounds(7L, List.of(1L, 2L));

        // Assert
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
        // Arrange
        when(openingRepository.findByAnimeIdIn(List.of(1L))).thenReturn(List.of());

        // Act and assert
        assertThatThrownBy(() -> roundService.generateRounds(7L, List.of(1L)))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Opening missing for anime 1");
    }

    @Test
    void activateFirstRound_marksFirstRoundActive() {
        // Arrange
        Round first = Round.builder().id(1L).roundNumber(1).status(RoundStatus.PENDING).build();
        when(roundRepository.findByGameIdOrderByRoundNumberAsc(7L)).thenReturn(List.of(first));

        // Act
        roundService.activateFirstRound(7L);

        // Assert
        assertThat(first.getStatus()).isEqualTo(RoundStatus.ACTIVE);
        assertThat(first.getStartedAt()).isNotNull();
        verify(roundRepository).save(first);
    }

    @Test
    void activateFirstRound_rejectsGameWithoutRounds() {
        // Arrange
        when(roundRepository.findByGameIdOrderByRoundNumberAsc(7L)).thenReturn(List.of());

        // Act and assert
        assertThatThrownBy(() -> roundService.activateFirstRound(7L))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("No rounds generated");
    }

    @Test
    void closeRoundIfEligible_closesRoundAfterAllPlayersAnswer() {
        // Arrange
        Round active = Round.builder().id(3L).startedAt(LocalDateTime.now()).durationSec(30).build();
        when(roundRepository.findByGameIdAndStatus(7L, RoundStatus.ACTIVE)).thenReturn(Optional.of(active));
        when(gamePlayerRepository.countByGameId(7L)).thenReturn(2L);
        when(roundAnswerRepository.countByRoundId(3L)).thenReturn(2L);
        when(roundRepository.closeRoundIfActive(3L)).thenReturn(1);

        // Act and assert
        assertThat(roundService.closeRoundIfEligible(7L)).isTrue();
        verify(roundRepository).closeRoundIfActive(3L);
    }

    @Test
    void closeRoundIfEligible_keepsRoundOpenWhilePlayersCanAnswer() {
        // Arrange
        Round active = Round.builder().id(3L).startedAt(LocalDateTime.now()).durationSec(30).build();
        when(roundRepository.findByGameIdAndStatus(7L, RoundStatus.ACTIVE)).thenReturn(Optional.of(active));
        when(gamePlayerRepository.countByGameId(7L)).thenReturn(2L);
        when(roundAnswerRepository.countByRoundId(3L)).thenReturn(1L);

        // Act and assert
        assertThat(roundService.closeRoundIfEligible(7L)).isFalse();
    }

    @Test
    void closeExpiredRounds_closesEveryExpiredRound() {
        // Arrange
        Round first = Round.builder().id(3L).build();
        Round second = Round.builder().id(4L).build();
        when(roundRepository.findExpiredActiveRounds(org.mockito.ArgumentMatchers.any()))
                .thenReturn(List.of(first, second));

        // Act
        roundService.closeExpiredRounds();

        // Assert
        verify(roundRepository).closeRoundIfActive(3L);
        verify(roundRepository).closeRoundIfActive(4L);
    }

    @Test
    void forceCloseActiveRound_closesActiveRound() {
        // Arrange
        Round active = Round.builder().id(3L).build();
        when(roundRepository.findByGameIdAndStatus(7L, RoundStatus.ACTIVE)).thenReturn(Optional.of(active));
        when(roundRepository.closeRoundIfActive(3L)).thenReturn(1);

        // Act
        roundService.forceCloseActiveRound(7L);

        // Assert
        verify(roundRepository).closeRoundIfActive(3L);
    }

    @Test
    void forceCloseActiveRound_rejectsWhenNoRoundIsActive() {
        // Arrange
        when(roundRepository.findByGameIdAndStatus(7L, RoundStatus.ACTIVE)).thenReturn(Optional.empty());

        // Act and assert
        assertThatThrownBy(() -> roundService.forceCloseActiveRound(7L))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("No active round to close");
    }

    @Test
    void advanceToNextRoundOrFinish_rejectsWhileRoundIsActive() {
        // Arrange
        when(roundRepository.findByGameIdAndStatus(7L, RoundStatus.ACTIVE))
                .thenReturn(Optional.of(Round.builder().id(3L).build()));

        // Act and assert
        assertThatThrownBy(() -> roundService.advanceToNextRoundOrFinish(7L))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("must be closed");
    }

    @Test
    void advanceToNextRoundOrFinish_activatesPendingRound() {
        // Arrange
        Round pending = Round.builder().id(4L).status(RoundStatus.PENDING).build();
        when(roundRepository.findByGameIdAndStatus(7L, RoundStatus.ACTIVE)).thenReturn(Optional.empty());
        when(roundRepository.findFirstPendingRound(7L)).thenReturn(Optional.of(pending));
        when(roundRepository.activatePendingRound(eq(4L), any())).thenReturn(1);

        // Act
        roundService.advanceToNextRoundOrFinish(7L);

        // Assert
        verify(roundRepository).activatePendingRound(eq(4L), any());
    }

    @Test
    void advanceToNextRoundOrFinish_finishesGameAfterLastRound() {
        // Arrange
        when(roundRepository.findByGameIdAndStatus(7L, RoundStatus.ACTIVE)).thenReturn(Optional.empty());
        when(roundRepository.findFirstPendingRound(7L)).thenReturn(Optional.empty());
        when(gameRepository.finishGameIfInProgress(7L)).thenReturn(1);

        // Act
        roundService.advanceToNextRoundOrFinish(7L);

        // Assert
        verify(gameRepository).finishGameIfInProgress(7L);
    }
}
