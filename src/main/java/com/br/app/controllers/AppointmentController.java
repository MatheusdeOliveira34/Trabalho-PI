package com.br.app.controllers;

import java.security.Principal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.br.app.dto.AppointmentDecisionDTO;
import com.br.app.dto.AppointmentRequestDTO;
import com.br.app.dto.AppointmentResponseDTO;
import com.br.app.dto.PublicAppointmentDTO;
import com.br.app.services.AppointmentService;

@RestController
@RequestMapping("/appointments")
public class AppointmentController {

    private final AppointmentService appointmentService;

    public AppointmentController(AppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    @GetMapping("/public")
    public List<PublicAppointmentDTO> listPublic() {
        return appointmentService.listPublic();
    }

    @GetMapping
    public List<AppointmentResponseDTO> list(
        Principal principal,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required = false) List<Long> professorIds,
        @RequestParam(defaultValue = "false") boolean onlyConfirmed
    ) {
        return appointmentService.list(principal.getName(), from, to, professorIds, onlyConfirmed);
    }

    @PostMapping
    public ResponseEntity<AppointmentResponseDTO> create(
        Principal principal,
        @RequestBody AppointmentRequestDTO request
    ) {
        AppointmentResponseDTO created = appointmentService.create(principal.getName(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public AppointmentResponseDTO update(
        Principal principal,
        @PathVariable Long id,
        @RequestBody AppointmentRequestDTO request
    ) {
        return appointmentService.update(principal.getName(), id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(Principal principal, @PathVariable Long id) {
        appointmentService.delete(principal.getName(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/response")
    public AppointmentResponseDTO respond(
        Principal principal,
        @PathVariable Long id,
        @RequestBody AppointmentDecisionDTO request
    ) {
        return appointmentService.respond(principal.getName(), id, request.status());
    }
}
