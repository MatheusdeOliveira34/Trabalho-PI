package com.br.app.model;

import java.util.List;

import org.springframework.stereotype.Component;

import com.br.app.dto.AppointmentRequestDTO;
import com.br.app.dto.AppointmentResponseDTO;
import com.br.app.dto.ParticipantResponseDTO;
import com.br.app.entities.Appointment;
import com.br.app.entities.AppointmentParticipant;

@Component
public class AppointmentMapper {

    public Appointment toEntity(AppointmentRequestDTO dto) {
        Appointment appointment = new Appointment();
        appointment.setTitle(dto.title());
        appointment.setStudentName(dto.studentName());
        appointment.setStartAt(dto.start());
        appointment.setEndAt(dto.end());
        return appointment;
    }

    public AppointmentResponseDTO toDTO(Appointment appointment, Long onlyUserId) {
        List<ParticipantResponseDTO> participants = appointment.getParticipants().stream()
            .filter(participant -> onlyUserId == null || participant.getUser().getId().equals(onlyUserId))
            .map(this::toParticipantDTO)
            .toList();

        return new AppointmentResponseDTO(
            appointment.getId(),
            appointment.getTitle(),
            appointment.getStudentName(),
            appointment.getStartAt(),
            appointment.getEndAt(),
            participants
        );
    }

    private ParticipantResponseDTO toParticipantDTO(AppointmentParticipant participant) {
        return new ParticipantResponseDTO(
            participant.getUser().getId(),
            participant.getUser().getName(),
            participant.getStatus().name()
        );
    }
}
