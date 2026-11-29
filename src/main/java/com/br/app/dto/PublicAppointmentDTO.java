package com.br.app.dto;

import java.time.LocalDateTime;
import java.util.List;

public record PublicAppointmentDTO(
    Long id,
    String title,
    String theme,
    String studentName,
    String advisor,
    String coAdvisor,
    LocalDateTime start,
    LocalDateTime end,
    List<String> professors
) {}
