package com.br.app.services;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.br.app.entities.AppointmentStatus;
import com.br.app.entities.MatchStatus;
import com.br.app.entities.OverallStatus;
import com.br.app.entities.ProfessorSlotState;

class AvailabilityMatcherTest {

    private static ProfessorSlotState state(AppointmentStatus response) {
        return AvailabilityMatcher.stateOf(response, false);
    }

    @Test
    void ca01_todosDisponiveisFicaCompativel() {
        List<ProfessorSlotState> states = List.of(
            state(AppointmentStatus.ACCEPTED),
            state(AppointmentStatus.ACCEPTED),
            state(AppointmentStatus.ACCEPTED)
        );
        assertThat(AvailabilityMatcher.match(states)).isEqualTo(MatchStatus.COMPATIBLE);
    }

    @Test
    void ca02_umPendenteFicaAguardando() {
        List<ProfessorSlotState> states = List.of(
            state(AppointmentStatus.ACCEPTED),
            state(AppointmentStatus.ACCEPTED),
            state(AppointmentStatus.PENDING)
        );
        assertThat(AvailabilityMatcher.match(states)).isEqualTo(MatchStatus.WAITING);
    }

    @Test
    void ca03_recusadoVencePendente() {
        List<ProfessorSlotState> states = List.of(
            state(AppointmentStatus.ACCEPTED),
            state(AppointmentStatus.DECLINED),
            state(AppointmentStatus.PENDING)
        );
        assertThat(AvailabilityMatcher.match(states)).isEqualTo(MatchStatus.INCOMPATIBLE);
    }

    @Test
    void ca04_naoConvidadoFicaIncompativel() {
        assertThat(state(null)).isEqualTo(ProfessorSlotState.NOT_INVITED);
        List<ProfessorSlotState> states = List.of(state(AppointmentStatus.ACCEPTED), state(null));
        assertThat(AvailabilityMatcher.match(states)).isEqualTo(MatchStatus.INCOMPATIBLE);
    }

    @Test
    void ocupadoVemAntesDaResposta() {
        assertThat(AvailabilityMatcher.stateOf(AppointmentStatus.ACCEPTED, true)).isEqualTo(ProfessorSlotState.OCCUPIED);
        assertThat(AvailabilityMatcher.match(List.of(ProfessorSlotState.OCCUPIED))).isEqualTo(MatchStatus.INCOMPATIBLE);
    }

    @Test
    void ca08_listaVaziaNuncaECompativel() {
        assertThat(AvailabilityMatcher.match(List.of())).isEqualTo(MatchStatus.INCOMPATIBLE);
    }

    @Test
    void statusGeralDaBanca() {
        assertThat(OverallStatus.of(List.of(AppointmentStatus.ACCEPTED, AppointmentStatus.ACCEPTED)))
            .isEqualTo(OverallStatus.CONFIRMED);
        assertThat(OverallStatus.of(List.of(AppointmentStatus.ACCEPTED, AppointmentStatus.PENDING)))
            .isEqualTo(OverallStatus.WAITING);
        assertThat(OverallStatus.of(List.of(AppointmentStatus.PENDING, AppointmentStatus.DECLINED)))
            .isEqualTo(OverallStatus.DECLINED);
        assertThat(OverallStatus.of(List.of())).isEqualTo(OverallStatus.WAITING);
    }
}
