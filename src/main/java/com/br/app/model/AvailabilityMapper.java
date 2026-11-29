package com.br.app.model;

import java.util.List;

import org.springframework.stereotype.Component;

import com.br.app.dto.AvailabilitySlotResponseDTO;
import com.br.app.dto.IntervalDTO;
import com.br.app.dto.SlotProfessorDTO;
import com.br.app.entities.AvailabilityResponse;
import com.br.app.entities.AvailabilitySlot;
import com.br.app.entities.MatchStatus;

@Component
public class AvailabilityMapper {

    public AvailabilitySlot toEntity(IntervalDTO dto) {
        AvailabilitySlot slot = new AvailabilitySlot();
        slot.setStartAt(dto.start());
        slot.setEndAt(dto.end());
        return slot;
    }

    /** Visão do ADMIN: cor do cruzamento e estado de cada professor. */
    public AvailabilitySlotResponseDTO toAdminDTO(
        AvailabilitySlot slot,
        MatchStatus matchStatus,
        List<SlotProfessorDTO> professors,
        List<Long> appointmentIds
    ) {
        return new AvailabilitySlotResponseDTO(
            slot.getId(),
            slot.getStartAt(),
            slot.getEndAt(),
            matchStatus.name(),
            professors,
            appointmentIds,
            null,
            null
        );
    }

    /** Visão do PROFESSOR: só a resposta dele. */
    public AvailabilitySlotResponseDTO toProfessorDTO(AvailabilityResponse response, boolean locked) {
        AvailabilitySlot slot = response.getSlot();
        return new AvailabilitySlotResponseDTO(
            slot.getId(),
            slot.getStartAt(),
            slot.getEndAt(),
            null,
            null,
            null,
            response.getStatus().name(),
            locked
        );
    }
}
