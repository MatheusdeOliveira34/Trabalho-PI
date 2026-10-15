package com.br.app.services;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.br.app.dto.AppointmentRequestDTO;
import com.br.app.dto.AppointmentResponseDTO;
import com.br.app.dto.PublicAppointmentDTO;
import com.br.app.entities.Appointment;
import com.br.app.entities.AppointmentParticipant;
import com.br.app.entities.AppointmentStatus;
import com.br.app.entities.Role;
import com.br.app.entities.User;
import com.br.app.model.AppointmentMapper;
import com.br.app.repositories.AppointmentParticipantRepository;
import com.br.app.repositories.AppointmentRepository;
import com.br.app.repositories.UserRepository;

@Service
public class AppointmentService {

    private static final List<AppointmentStatus> BLOCKING = List.of(
        AppointmentStatus.PENDING,
        AppointmentStatus.ACCEPTED
    );

    private final AppointmentRepository appointmentRepository;
    private final AppointmentParticipantRepository participantRepository;
    private final UserRepository userRepository;
    private final AppointmentMapper appointmentMapper;

    public AppointmentService(
        AppointmentRepository appointmentRepository,
        AppointmentParticipantRepository participantRepository,
        UserRepository userRepository,
        AppointmentMapper appointmentMapper
    ) {
        this.appointmentRepository = appointmentRepository;
        this.participantRepository = participantRepository;
        this.userRepository = userRepository;
        this.appointmentMapper = appointmentMapper;
    }

    @Transactional(readOnly = true)
    public List<AppointmentResponseDTO> list(String email) {
        User current = findUser(email);
        if (current.getRole() == Role.ADMIN) {
            return appointmentRepository.findByUserEmailIgnoreCaseOrderByStartAtAsc(email).stream()
                .map(appointment -> appointmentMapper.toDTO(appointment, null))
                .toList();
        }

        return appointmentRepository.findDistinctByParticipantsUserEmailIgnoreCaseOrderByStartAtAsc(email).stream()
            .map(appointment -> appointmentMapper.toDTO(appointment, current.getId()))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<PublicAppointmentDTO> listPublic() {
        return appointmentRepository.findFullyAccepted(AppointmentStatus.ACCEPTED).stream()
            .map(appointment -> new PublicAppointmentDTO(
                appointment.getId(),
                appointment.getStudentName(),
                appointment.getStartAt(),
                appointment.getEndAt(),
                appointment.getParticipants().stream()
                    .map(participant -> participant.getUser().getName())
                    .toList()
            ))
            .toList();
    }

    @Transactional
    public AppointmentResponseDTO create(String email, AppointmentRequestDTO request) {
        User admin = findUser(email);
        requireAdmin(admin);
        String title = normalizeTitle(request.title());
        String studentName = normalizeStudent(request.studentName());
        validatePeriod(request.start(), request.end());
        List<User> selected = resolveParticipants(request.userIds(), admin);

        for (User user : selected) {
            ensureAvailable(user, request.start(), request.end(), null);
        }

        Appointment appointment = appointmentMapper.toEntity(request);
        appointment.setUser(admin);
        appointment.setTitle(title);
        appointment.setStudentName(studentName);
        for (User user : selected) {
            appointment.getParticipants().add(newParticipant(appointment, user));
        }

        return appointmentMapper.toDTO(appointmentRepository.save(appointment), null);
    }

    @Transactional
    public AppointmentResponseDTO update(String email, Long id, AppointmentRequestDTO request) {
        User admin = findUser(email);
        requireAdmin(admin);
        Appointment appointment = findCreated(email, id);
        String title = normalizeTitle(request.title());
        String studentName = normalizeStudent(request.studentName());
        validatePeriod(request.start(), request.end());
        List<User> selected = resolveParticipants(request.userIds(), admin);

        boolean timeChanged = !request.start().equals(appointment.getStartAt())
            || !request.end().equals(appointment.getEndAt());

        Map<Long, AppointmentParticipant> currentByUser = new HashMap<>();
        for (AppointmentParticipant participant : appointment.getParticipants()) {
            currentByUser.put(participant.getUser().getId(), participant);
        }

        for (User user : selected) {
            AppointmentParticipant existing = currentByUser.get(user.getId());
            boolean willOccupy = existing == null
                || timeChanged
                || existing.getStatus() != AppointmentStatus.DECLINED;
            if (willOccupy) {
                ensureAvailable(user, request.start(), request.end(), appointment.getId());
            }
        }

        appointment.setTitle(title);
        appointment.setStudentName(studentName);
        appointment.setStartAt(request.start());
        appointment.setEndAt(request.end());

        List<Long> selectedIds = selected.stream().map(User::getId).toList();
        appointment.getParticipants().removeIf(participant -> !selectedIds.contains(participant.getUser().getId()));

        for (User user : selected) {
            AppointmentParticipant existing = currentByUser.get(user.getId());
            if (existing == null) {
                appointment.getParticipants().add(newParticipant(appointment, user));
            } else if (timeChanged) {
                existing.setStatus(AppointmentStatus.PENDING);
            }
        }

        return appointmentMapper.toDTO(appointmentRepository.save(appointment), null);
    }

    @Transactional
    public void delete(String email, Long id) {
        User admin = findUser(email);
        requireAdmin(admin);
        Appointment appointment = findCreated(email, id);
        appointmentRepository.delete(appointment);
    }

    @Transactional
    public AppointmentResponseDTO respond(String email, Long id, String status) {
        User current = findUser(email);
        AppointmentParticipant participant = participantRepository
            .findByAppointmentIdAndUserEmailIgnoreCase(id, email)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Agendamento não encontrado"));

        Appointment appointment = participant.getAppointment();
        AppointmentStatus decision = parseDecision(status);
        if (decision == AppointmentStatus.ACCEPTED) {
            ensureAvailable(current, appointment.getStartAt(), appointment.getEndAt(), appointment.getId());
        }

        participant.setStatus(decision);
        return appointmentMapper.toDTO(appointment, current.getId());
    }

    private AppointmentParticipant newParticipant(Appointment appointment, User user) {
        AppointmentParticipant participant = new AppointmentParticipant();
        participant.setAppointment(appointment);
        participant.setUser(user);
        participant.setStatus(AppointmentStatus.PENDING);
        return participant;
    }

    private List<User> resolveParticipants(List<Long> userIds, User admin) {
        if (userIds == null || userIds.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selecione pelo menos um professor");
        }

        List<Long> ids = userIds.stream().distinct().toList();
        if (ids.contains(admin.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O administrador não participa do agendamento");
        }

        List<User> selected = userRepository.findAllById(ids);
        if (selected.size() != ids.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Usuário não encontrado");
        }
        return selected;
    }

    private void ensureAvailable(User user, LocalDateTime start, LocalDateTime end, Long excludeAppointmentId) {
        boolean overlapping = excludeAppointmentId == null
            ? participantRepository.existsBlockingOverlap(user.getId(), start, end, BLOCKING)
            : participantRepository.existsBlockingOverlapExcluding(user.getId(), start, end, excludeAppointmentId, BLOCKING);

        if (overlapping) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Já existe um agendamento nesse horário para " + user.getName()
            );
        }
    }

    private String normalizeStudent(String studentName) {
        if (studentName == null || studentName.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe o nome do aluno");
        }
        String normalized = studentName.trim();
        if (normalized.length() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O nome do aluno pode ter no máximo 100 caracteres");
        }
        return normalized;
    }

    private String normalizeTitle(String title) {
        if (title == null || title.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe o título do agendamento");
        }
        String normalized = title.trim();
        if (normalized.length() > 150) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O título pode ter no máximo 150 caracteres");
        }
        return normalized;
    }

    private void validatePeriod(LocalDateTime start, LocalDateTime end) {
        if (start == null || end == null || !end.isAfter(start)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O horário de fim precisa ser depois do início");
        }
    }

    private AppointmentStatus parseDecision(String status) {
        if (status == null || status.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe a resposta");
        }
        try {
            AppointmentStatus decision = AppointmentStatus.valueOf(status.trim());
            if (decision == AppointmentStatus.PENDING) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Resposta inválida");
            }
            return decision;
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Resposta inválida");
        }
    }

    private void requireAdmin(User user) {
        if (user.getRole() != Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Apenas o administrador pode alterar agendamentos");
        }
    }

    private User findUser(String email) {
        return userRepository.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuário não autenticado"));
    }

    private Appointment findCreated(String email, Long id) {
        return appointmentRepository.findByIdAndUserEmailIgnoreCase(id, email)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Agendamento não encontrado"));
    }
}
