package com.br.app.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

public record AvailabilitySlotRequestDTO(
    @NotEmpty(message = "Selecione pelo menos um professor") List<Long> professorIds,
    @NotEmpty(message = "Informe pelo menos um horário")
    @Size(max = 200, message = "Envie no máximo 200 horários por vez")
    List<@Valid IntervalDTO> intervals
) {}
