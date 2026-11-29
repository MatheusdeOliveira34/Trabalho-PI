package com.br.app.dto;

import java.time.LocalDateTime;
import java.util.List;

public record AppointmentRequestDTO(
    String title,
    String theme,
    String studentName,
    Long advisorId,
    Long coAdvisorId,
    LocalDateTime start,
    LocalDateTime end,
    List<Long> userIds,
    Long slotId
) {}
