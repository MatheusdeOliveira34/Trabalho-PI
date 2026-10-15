package com.br.app.dto;

import java.time.LocalDateTime;
import java.util.List;

public record AppointmentResponseDTO(
    Long id,
    String title,
    String studentName,
    LocalDateTime start,
    LocalDateTime end,
    List<ParticipantResponseDTO> participants
) {}
