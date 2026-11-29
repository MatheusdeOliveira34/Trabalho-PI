package com.br.app.model;

import java.util.List;

import org.springframework.stereotype.Component;

import com.br.app.dto.AppointmentRequestDTO;
import com.br.app.dto.AppointmentResponseDTO;
import com.br.app.dto.ParticipantResponseDTO;
import com.br.app.dto.PublicAppointmentDTO;
import com.br.app.dto.UserSummaryDTO;
import com.br.app.entities.Appointment;
import com.br.app.entities.AppointmentParticipant;
import com.br.app.entities.OverallStatus;
import com.br.app.entities.User;

@Component
public class AppointmentMapper {

    public Appointment toEntity(AppointmentRequestDTO dto) {
        Appointment appointment = new Appointment();
        appointment.setTitle(dto.title());
        appointment.setTheme(dto.theme());
        appointment.setStudentName(dto.studentName());
        appointment.setStartAt(dto.start());
        appointment.setEndAt(dto.end());
        return appointment;
    }

    /**
     * onlyUserId nulo: visão do ADMIN, com a resposta de todos.
     * onlyUserId preenchido: visão do PROFESSOR, só a resposta dele e os nomes dos colegas (RN24).
     */
    public AppointmentResponseDTO toDTO(Appointment appointment, Long onlyUserId) {
        List<AppointmentParticipant> all = appointment.getParticipants();

        List<ParticipantResponseDTO> participants = all.stream()
            .filter(participant -> onlyUserId == null || participant.getUser().getId().equals(onlyUserId))
            .map(this::toParticipantDTO)
            .toList();

        List<UserSummaryDTO> colleagues = onlyUserId == null
            ? List.of()
            : all.stream()
                .filter(participant -> !participant.getUser().getId().equals(onlyUserId))
                .map(participant -> toSummary(participant.getUser()))
                .toList();

        return new AppointmentResponseDTO(
            appointment.getId(),
            appointment.getTitle(),
            appointment.getTheme(),
            appointment.getStudentName(),
            toSummary(appointment.getAdvisor()),
            toSummary(appointment.getCoAdvisor()),
            appointment.getStartAt(),
            appointment.getEndAt(),
            appointment.getSlot() == null ? null : appointment.getSlot().getId(),
            overallStatus(appointment).name(),
            participants,
            colleagues
        );
    }

    public PublicAppointmentDTO toPublicDTO(Appointment appointment) {
        return new PublicAppointmentDTO(
            appointment.getId(),
            appointment.getTitle(),
            appointment.getTheme(),
            appointment.getStudentName(),
            appointment.getAdvisor() == null ? null : appointment.getAdvisor().getName(),
            appointment.getCoAdvisor() == null ? null : appointment.getCoAdvisor().getName(),
            appointment.getStartAt(),
            appointment.getEndAt(),
            appointment.getParticipants().stream()
                .map(participant -> participant.getUser().getName())
                .toList()
        );
    }

    public OverallStatus overallStatus(Appointment appointment) {
        return OverallStatus.of(
            appointment.getParticipants().stream().map(AppointmentParticipant::getStatus).toList()
        );
    }

    private UserSummaryDTO toSummary(User user) {
        return user == null ? null : new UserSummaryDTO(user.getId(), user.getName());
    }

    private ParticipantResponseDTO toParticipantDTO(AppointmentParticipant participant) {
        return new ParticipantResponseDTO(
            participant.getUser().getId(),
            participant.getUser().getName(),
            participant.getStatus().name()
        );
    }
}
