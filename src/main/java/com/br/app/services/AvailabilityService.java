package com.br.app.services;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.br.app.dto.AvailabilitySlotRequestDTO;
import com.br.app.dto.AvailabilitySlotResponseDTO;
import com.br.app.dto.IntervalDTO;
import com.br.app.dto.SlotProfessorDTO;
import com.br.app.entities.Appointment;
import com.br.app.entities.AppointmentParticipant;
import com.br.app.entities.AppointmentStatus;
import com.br.app.entities.AvailabilityResponse;
import com.br.app.entities.AvailabilitySlot;
import com.br.app.entities.MatchStatus;
import com.br.app.entities.ProfessorSlotState;
import com.br.app.entities.Role;
import com.br.app.entities.User;
import com.br.app.model.AvailabilityMapper;
import com.br.app.repositories.AppointmentParticipantRepository;
import com.br.app.repositories.AppointmentRepository;
import com.br.app.repositories.AvailabilityResponseRepository;
import com.br.app.repositories.AvailabilitySlotRepository;
import com.br.app.repositories.UserRepository;

@Service
public class AvailabilityService {

    private static final List<AppointmentStatus> BLOCKING = List.of(
        AppointmentStatus.PENDING,
        AppointmentStatus.ACCEPTED
    );

    private final AvailabilitySlotRepository slotRepository;
    private final AvailabilityResponseRepository responseRepository;
    private final AppointmentRepository appointmentRepository;
    private final AppointmentParticipantRepository participantRepository;
    private final UserRepository userRepository;
    private final AvailabilityMapper availabilityMapper;

    public AvailabilityService(
        AvailabilitySlotRepository slotRepository,
        AvailabilityResponseRepository responseRepository,
        AppointmentRepository appointmentRepository,
        AppointmentParticipantRepository participantRepository,
        UserRepository userRepository,
        AvailabilityMapper availabilityMapper
    ) {
        this.slotRepository = slotRepository;
        this.responseRepository = responseRepository;
        this.appointmentRepository = appointmentRepository;
        this.participantRepository = participantRepository;
        this.userRepository = userRepository;
        this.availabilityMapper = availabilityMapper;
    }

    /** RF01: cria os horários em lote. Um intervalo inválido recusa o lote inteiro (RNF08). */
    @Transactional
    public List<AvailabilitySlotResponseDTO> create(String email, AvailabilitySlotRequestDTO request) {
        User admin = findUser(email);
        requireAdmin(admin);
        List<User> professors = resolveProfessors(request.professorIds());

        LocalDateTime now = LocalDateTime.now();
        List<AvailabilitySlot> slots = new ArrayList<>();
        for (IntervalDTO interval : request.intervals()) {
            if (!interval.end().isAfter(interval.start())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "O fim precisa ser depois do início: " + interval.start());
            }
            if (interval.start().isBefore(now)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "O horário não pode estar no passado: " + interval.start());
            }

            AvailabilitySlot slot = availabilityMapper.toEntity(interval);
            slot.setOwner(admin);
            for (User professor : professors) {
                AvailabilityResponse response = new AvailabilityResponse();
                response.setSlot(slot);
                response.setProfessor(professor);
                response.setStatus(AppointmentStatus.PENDING);
                slot.getResponses().add(response);
            }
            slots.add(slot);
        }

        return cross(slotRepository.saveAll(slots), null);
    }

    /** RF03/RF08 para ADMIN (com cruzamento) e RF05 para PROFESSOR (só a resposta dele). */
    @Transactional(readOnly = true)
    public List<AvailabilitySlotResponseDTO> list(
        String email,
        LocalDate fromDate,
        LocalDate toDate,
        List<Long> professorIds,
        boolean onlyCompatible
    ) {
        User current = findUser(email);
        Period period = Period.of(fromDate, toDate, LocalDateTime.now());
        LocalDateTime from = period.from();
        LocalDateTime to = period.to();

        if (current.getRole() != Role.ADMIN) {
            LocalDateTime now = LocalDateTime.now();
            return responseRepository.findByProfessorInPeriod(current.getId(), from, to).stream()
                .map(response -> availabilityMapper.toProfessorDTO(response, isLocked(response.getSlot(), now)))
                .toList();
        }

        List<Long> filter = professorIds == null || professorIds.isEmpty()
            ? null
            : professorIds.stream().distinct().toList();

        List<AvailabilitySlotResponseDTO> result = cross(slotRepository.findByOwnerInPeriod(current.getId(), from, to), filter);
        if (onlyCompatible) {
            return result.stream()
                .filter(slot -> MatchStatus.COMPATIBLE.name().equals(slot.matchStatus()))
                .toList();
        }
        return result;
    }

    /** RF04: exclui o horário e as respostas. Bancas criadas a partir dele ficam sem slot (RN07). */
    @Transactional
    public void delete(String email, Long id) {
        User admin = findUser(email);
        requireAdmin(admin);
        AvailabilitySlot slot = slotRepository.findByIdAndOwnerId(id, admin.getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Horário não encontrado"));
        slotRepository.delete(slot);
    }

    /** RF06: o professor responde disponível ou indisponível até o início do horário (RN09 a RN11). */
    @Transactional
    public AvailabilitySlotResponseDTO respond(String email, Long id, String status) {
        User current = findUser(email);
        AppointmentStatus decision = parseDecision(status);

        AvailabilitySlot slot = slotRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Horário não encontrado"));
        AvailabilityResponse response = responseRepository.findBySlotIdAndProfessorId(slot.getId(), current.getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Você não foi convidado para este horário"));

        LocalDateTime now = LocalDateTime.now();
        if (isLocked(slot, now)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Horário já passou");
        }

        response.setStatus(decision);
        response.setRespondedAt(now);
        return availabilityMapper.toProfessorDTO(response, false);
    }

    /**
     * Cruzamento (seção 4.3). Número fixo de consultas, nunca uma por horário (RNF06):
     * respostas dos horários, nomes dos professores do filtro, bancas que sobrepõem o período
     * e bancas criadas a partir dos horários.
     */
    private List<AvailabilitySlotResponseDTO> cross(List<AvailabilitySlot> slots, List<Long> filter) {
        if (slots.isEmpty()) {
            return List.of();
        }

        List<Long> slotIds = slots.stream().map(AvailabilitySlot::getId).toList();

        Map<Long, Map<Long, AppointmentStatus>> responsesBySlot = new HashMap<>();
        Map<Long, String> names = new HashMap<>();
        for (AvailabilityResponse response : responseRepository.findBySlotIdIn(slotIds)) {
            responsesBySlot
                .computeIfAbsent(response.getSlot().getId(), key -> new HashMap<>())
                .put(response.getProfessor().getId(), response.getStatus());
            names.put(response.getProfessor().getId(), response.getProfessor().getName());
        }

        Set<Long> professorIds = new LinkedHashSet<>();
        if (filter != null) {
            List<User> filtered = userRepository.findAllById(filter);
            if (filtered.size() != filter.size()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Professor não encontrado");
            }
            for (User user : filtered) {
                names.put(user.getId(), user.getName());
            }
            professorIds.addAll(filter);
        } else {
            responsesBySlot.values().forEach(byProfessor -> professorIds.addAll(byProfessor.keySet()));
        }

        LocalDateTime periodStart = slots.stream().map(AvailabilitySlot::getStartAt).min(Comparator.naturalOrder()).get();
        LocalDateTime periodEnd = slots.stream().map(AvailabilitySlot::getEndAt).max(Comparator.naturalOrder()).get();
        Map<Long, List<Appointment>> busyByProfessor = new HashMap<>();
        if (!professorIds.isEmpty()) {
            for (AppointmentParticipant participant : participantRepository.findBlockingInPeriod(professorIds, periodStart, periodEnd, BLOCKING)) {
                busyByProfessor
                    .computeIfAbsent(participant.getUser().getId(), key -> new ArrayList<>())
                    .add(participant.getAppointment());
            }
        }

        Map<Long, List<Long>> appointmentsBySlot = new HashMap<>();
        for (Appointment appointment : appointmentRepository.findBySlotIdIn(slotIds)) {
            appointmentsBySlot
                .computeIfAbsent(appointment.getSlot().getId(), key -> new ArrayList<>())
                .add(appointment.getId());
        }

        List<AvailabilitySlotResponseDTO> result = new ArrayList<>();
        for (AvailabilitySlot slot : slots) {
            Map<Long, AppointmentStatus> responses = responsesBySlot.getOrDefault(slot.getId(), Map.of());
            // RN16: sem filtro, P = todos os convidados daquele horário.
            Set<Long> candidates = filter != null ? new LinkedHashSet<>(filter) : responses.keySet();

            List<ProfessorSlotState> states = new ArrayList<>();
            List<SlotProfessorDTO> professors = new ArrayList<>();
            for (Long professorId : candidates) {
                boolean occupied = busyByProfessor.getOrDefault(professorId, List.of()).stream()
                    .anyMatch(appointment -> appointment.getStartAt().isBefore(slot.getEndAt())
                        && appointment.getEndAt().isAfter(slot.getStartAt()));
                ProfessorSlotState state = AvailabilityMatcher.stateOf(responses.get(professorId), occupied);
                states.add(state);
                professors.add(new SlotProfessorDTO(professorId, names.get(professorId), state.name()));
            }
            professors.sort(Comparator.comparing(SlotProfessorDTO::name, Comparator.nullsLast(String::compareToIgnoreCase)));

            result.add(availabilityMapper.toAdminDTO(
                slot,
                AvailabilityMatcher.match(states),
                professors,
                appointmentsBySlot.getOrDefault(slot.getId(), List.of())
            ));
        }
        return result;
    }

    private boolean isLocked(AvailabilitySlot slot, LocalDateTime now) {
        return !slot.getStartAt().isAfter(now);
    }

    private List<User> resolveProfessors(List<Long> professorIds) {
        List<Long> ids = professorIds.stream().distinct().toList();
        List<User> selected = userRepository.findAllById(ids);
        for (Long id : ids) {
            User user = selected.stream().filter(item -> item.getId().equals(id)).findFirst().orElse(null);
            if (user == null || user.getRole() != Role.PROFESSOR) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Usuário não é professor: " + id);
            }
        }
        return selected;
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
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Apenas o administrador pode alterar horários");
        }
    }

    private User findUser(String email) {
        return userRepository.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuário não autenticado"));
    }
}
