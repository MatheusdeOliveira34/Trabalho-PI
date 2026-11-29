package com.br.app.services;

import java.util.Collection;

import com.br.app.entities.AppointmentStatus;
import com.br.app.entities.MatchStatus;
import com.br.app.entities.ProfessorSlotState;

/** Regra da cor do cruzamento. Classe pura: sem Spring e sem banco (RNF11). */
public final class AvailabilityMatcher {

    private AvailabilityMatcher() {
    }

    /** Seção 4.3, na ordem da tabela. response é null quando o professor não foi convidado. */
    public static ProfessorSlotState stateOf(AppointmentStatus response, boolean occupiedByDefense) {
        if (occupiedByDefense) {
            return ProfessorSlotState.OCCUPIED;
        }
        if (response == null) {
            return ProfessorSlotState.NOT_INVITED;
        }
        switch (response) {
            case DECLINED:
                return ProfessorSlotState.UNAVAILABLE;
            case PENDING:
                return ProfessorSlotState.WAITING;
            case ACCEPTED:
                return ProfessorSlotState.AVAILABLE;
            default:
                throw new IllegalStateException("Status desconhecido: " + response);
        }
    }

    /** RN13 a RN15. Lista vazia nunca é compatível. */
    public static MatchStatus match(Collection<ProfessorSlotState> states) {
        if (states == null || states.isEmpty()) {
            return MatchStatus.INCOMPATIBLE;
        }
        boolean waiting = false;
        for (ProfessorSlotState state : states) {
            if (state == ProfessorSlotState.OCCUPIED
                    || state == ProfessorSlotState.NOT_INVITED
                    || state == ProfessorSlotState.UNAVAILABLE) {
                return MatchStatus.INCOMPATIBLE;
            }
            if (state == ProfessorSlotState.WAITING) {
                waiting = true;
            }
        }
        return waiting ? MatchStatus.WAITING : MatchStatus.COMPATIBLE;
    }
}
