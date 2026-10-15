package com.br.app.dto;

public record ParticipantResponseDTO(
    Long userId,
    String name,
    String status
) {}
