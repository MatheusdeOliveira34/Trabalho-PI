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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.br.app.dto.AppointmentDecisionDTO;
import com.br.app.dto.AvailabilitySlotRequestDTO;
import com.br.app.dto.AvailabilitySlotResponseDTO;
import com.br.app.services.AvailabilityService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/availability-slots")
public class AvailabilitySlotController {

    private final AvailabilityService availabilityService;

    public AvailabilitySlotController(AvailabilityService availabilityService) {
        this.availabilityService = availabilityService;
    }

    @PostMapping
    public ResponseEntity<List<AvailabilitySlotResponseDTO>> create(
        Principal principal,
        @Valid @RequestBody AvailabilitySlotRequestDTO request
    ) {
        List<AvailabilitySlotResponseDTO> created = availabilityService.create(principal.getName(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    public List<AvailabilitySlotResponseDTO> list(
        Principal principal,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required = false) List<Long> professorIds,
        @RequestParam(defaultValue = "false") boolean onlyCompatible
    ) {
        return availabilityService.list(principal.getName(), from, to, professorIds, onlyCompatible);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(Principal principal, @PathVariable Long id) {
        availabilityService.delete(principal.getName(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/response")
    public AvailabilitySlotResponseDTO respond(
        Principal principal,
        @PathVariable Long id,
        @RequestBody AppointmentDecisionDTO request
    ) {
        return availabilityService.respond(principal.getName(), id, request.status());
    }
}
