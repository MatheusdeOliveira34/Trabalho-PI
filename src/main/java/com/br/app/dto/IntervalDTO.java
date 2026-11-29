package com.br.app.dto;

import java.time.LocalDateTime;

import jakarta.validation.constraints.NotNull;

public record IntervalDTO(
    @NotNull(message = "Informe o início do horário") LocalDateTime start,
    @NotNull(message = "Informe o fim do horário") LocalDateTime end
) {}
