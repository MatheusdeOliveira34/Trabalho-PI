package com.br.app.dto;

import java.time.LocalDateTime;
import java.util.List;

public record AppointmentRequestDTO(
    String title,
    String studentName,
    LocalDateTime start,
    LocalDateTime end,
    List<Long> userIds
) {}
