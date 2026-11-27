package com.safralogic.backend.modules.visit.domain.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;

/** A visita não lê o relógio: quem a muda diz o instante (o serviço o recebe da borda), e o domínio só o guarda. */
class VisitTimeTest {

    private static final LocalDateTime AT = LocalDateTime.of(2026, 11, 20, 10, 15, 30);

    @Test
    void finish_keepsTheGivenMomentAsTheEnd() {
        Visit visit = Visit.builder().id(1L).build();

        visit.finish(AT, null);

        assertThat(visit.getStatus()).isEqualTo(VisitStatus.FINALIZED);
        assertThat(visit.getEndDate()).isEqualTo(LocalDate.of(2026, 11, 20));
        assertThat(visit.getEndTime()).isEqualTo(LocalTime.of(10, 15, 30));
        assertThat(visit.getFinishedAtClient()).isNull();
    }

    @Test
    void finish_withTheClientInstant_keepsItBesideTheEnd() {
        Visit visit = Visit.builder().id(1L).build();
        Instant client = Instant.parse("2026-11-20T13:15:30Z");

        visit.finish(AT, client);

        assertThat(visit.getFinishedAtClient()).isEqualTo(client);
    }

    @Test
    void deactivate_andTouch_useTheGivenMoment() {
        Visit visit = Visit.builder().id(1L).build();

        visit.deactivate(AT);
        visit.touch(AT.plusMinutes(1));

        assertThat(visit.isActive()).isFalse();
        assertThat(visit.getDeactivatedAt()).isEqualTo(AT);
        assertThat(visit.getUpdatedAt()).isEqualTo(AT.plusMinutes(1));
    }

    @Test
    void isFinishedAt_isTrueOnlyForTheSameFinalizationEnd() {
        Visit visit = Visit.builder().id(1L).build();
        visit.finish(AT, null);

        assertThat(visit.isFinishedAt(LocalDate.of(2026, 11, 20), LocalTime.of(10, 15, 30))).isTrue();
        assertThat(visit.isFinishedAt(LocalDate.of(2026, 11, 20), LocalTime.of(11, 0))).isFalse();
        assertThat(Visit.builder().id(2L).build().isFinishedAt(null, null)).isFalse();
    }
}
