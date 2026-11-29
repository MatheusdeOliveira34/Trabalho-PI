package com.br.app.services;

import java.time.LocalDate;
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
import com.br.app.entities.AvailabilitySlot;
import com.br.app.entities.OverallStatus;
import com.br.app.entities.Role;
import com.br.app.entities.User;
import com.br.app.model.AppointmentMapper;
import com.br.app.repositories.AppointmentParticipantRepository;
import com.br.app.repositories.AppointmentRepository;
import com.br.app.repositories.AvailabilitySlotRepository;
import com.br.app.repositories.UserRepository;

@Service
public class AppointmentService {

    private static final List<AppointmentStatus> BLOCKING = List.of(
        AppointmentStatus.PENDING,
        AppointmentStatus.ACCEPTED
    );
    private static final int MIN_PROFESSORS = 3;
    private static final int MAX_PROFESSORS = 5;

    private final AppointmentRepository appointmentRepository;
    private final AppointmentParticipantRepository participantRepository;
    private final UserRepository userRepository;
    private final AvailabilitySlotRepository slotRepository;
    private final AppointmentMapper appointmentMapper;

    public AppointmentService(
        AppointmentRepository appointmentRepository,
        AppointmentParticipantRepository participantRepository,
        UserRepository userRepository,
        AvailabilitySlotRepository slotRepository,
        AppointmentMapper appointmentMapper
    ) {
        this.appointmentRepository = appointmentRepository;
        this.participantRepository = participantRepository;
        this.userRepository = userRepository;
        this.slotRepository = slotRepository;
        this.appointmentMapper = appointmentMapper;
    }

    /** ADMIN: bancas dele no período, com os filtros da tela de Bancas (RN34 a RN37). PROFESSOR: ignora os filtros. */
    @Transactional(readOnly = true)
    public List<AppointmentResponseDTO> list(
        String email,
        LocalDate fromDate,
        LocalDate toDate,
        List<Long> professorIds,
        boolean onlyConfirmed
    ) {
        User current = findUser(email);
        if (current.getRole() == Role.ADMIN) {
            Period period = Period.of(fromDate, toDate, LocalDate.now().atStartOfDay());
            return appointmentRepository.findByOwnerInPeriod(current.getId(), period.from(), period.to()).stream()
                .filter(appointment -> hasAllProfessors(appointment, professorIds))
                .filter(appointment -> !onlyConfirmed
                    || appointmentMapper.overallStatus(appointment) == OverallStatus.CONFIRMED)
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
            .map(appointmentMapper::toPublicDTO)
            .toList();
    }

    @Transactional
    public AppointmentResponseDTO create(String email, AppointmentRequestDTO request) {
        User admin = findUser(email);
        requireAdmin(admin);
        String title = normalizeTitle(request.title());
        String theme = normalizeTheme(request.theme());
        String studentName = normalizeStudent(request.studentName());
        validatePeriod(request.start(), request.end());
        validateAdvisorIds(request);
        AvailabilitySlot slot = resolveSlot(request, admin);
        List<User> selected = resolveParticipants(request.userIds(), admin);
        User advisor = findInBanca(selected, request.advisorId(), "O orientador precisa estar na banca");
        User coAdvisor = findInBanca(selected, request.coAdvisorId(), "O coorientador precisa estar na banca");

        for (User user : selected) {
            ensureAvailable(user, request.start(), request.end(), null);
        }

        Appointment appointment = appointmentMapper.toEntity(request);
        appointment.setUser(admin);
        appointment.setSlot(slot);
        appointment.setTitle(title);
        appointment.setTheme(theme);
        appointment.setStudentName(studentName);
        appointment.setAdvisor(advisor);
        appointment.setCoAdvisor(coAdvisor);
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
        String theme = normalizeTheme(request.theme());
        String studentName = normalizeStudent(request.studentName());
        validatePeriod(request.start(), request.end());
        validateAdvisorIds(request);
        List<User> selected = resolveParticipants(request.userIds(), admin);
        User advisor = findInBanca(selected, request.advisorId(), "O orientador precisa estar na banca");
        User coAdvisor = findInBanca(selected, request.coAdvisorId(), "O coorientador precisa estar na banca");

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
        appointment.setTheme(theme);
        appointment.setStudentName(studentName);
        appointment.setAdvisor(advisor);
        appointment.setCoAdvisor(coAdvisor);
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

    /** RN19 e RN20: slotId é opcional; se vier, o horário precisa ser do ADMIN e a banca caber dentro dele. */
    private AvailabilitySlot resolveSlot(AppointmentRequestDTO request, User admin) {
        if (request.slotId() == null) {
            return null;
        }
        AvailabilitySlot slot = slotRepository.findByIdAndOwnerId(request.slotId(), admin.getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Horário proposto não encontrado"));
        if (request.start().isBefore(slot.getStartAt()) || request.end().isAfter(slot.getEndAt())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A banca precisa caber dentro do horário proposto");
        }
        return slot;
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
        if (ids.size() < MIN_PROFESSORS || ids.size() > MAX_PROFESSORS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "A banca precisa ter de " + MIN_PROFESSORS + " a " + MAX_PROFESSORS + " professores");
        }
        if (ids.contains(admin.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O administrador não participa do agendamento");
        }

        List<User> selected = userRepository.findAllById(ids);
        if (selected.size() != ids.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Usuário não encontrado");
        }
        if (selected.stream().anyMatch(user -> user.getRole() != Role.PROFESSOR)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selecione apenas professores");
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

    /** RN26 e RN27: orientador obrigatório, coorientador opcional e diferente do orientador. */
    private void validateAdvisorIds(AppointmentRequestDTO request) {
        if (request.advisorId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe o orientador");
        }
        if (request.advisorId().equals(request.coAdvisorId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O coorientador precisa ser diferente do orientador");
        }
    }

    /** RN28: orientador e coorientador fazem parte da banca. */
    private User findInBanca(List<User> selected, Long userId, String message) {
        if (userId == null) {
            return null;
        }
        return selected.stream()
            .filter(user -> user.getId().equals(userId))
            .findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, message));
    }

    /** RN36: a banca precisa ter todos os professores do filtro. */
    private boolean hasAllProfessors(Appointment appointment, List<Long> professorIds) {
        if (professorIds == null || professorIds.isEmpty()) {
            return true;
        }
        List<Long> members = appointment.getParticipants().stream()
            .map(participant -> participant.getUser().getId())
            .toList();
        return members.containsAll(professorIds);
    }

    private String normalizeTheme(String theme) {
        if (theme == null || theme.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe o tema do TCC");
        }
        String normalized = theme.trim();
        if (normalized.length() > 150) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O tema pode ter no máximo 150 caracteres");
        }
        return normalized;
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
