package com.br.app.dto;

import java.time.LocalDateTime;
import java.util.List;

public record PublicAppointmentDTO(
    Long id,
    String studentName,
    LocalDateTime start,
    LocalDateTime end,
    List<String> professors
) {}
