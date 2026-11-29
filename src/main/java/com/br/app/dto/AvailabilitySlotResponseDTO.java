package com.br.app.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Um horário proposto. O ADMIN recebe matchStatus, professors e appointmentIds.
 * O PROFESSOR recebe myResponse e locked. Campos nulos não vão no JSON.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AvailabilitySlotResponseDTO(
    Long id,
    LocalDateTime start,
    LocalDateTime end,
    String matchStatus,
    List<SlotProfessorDTO> professors,
    List<Long> appointmentIds,
    String myResponse,
    Boolean locked
) {}
