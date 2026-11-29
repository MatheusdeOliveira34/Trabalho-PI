package com.br.app.dto;

import java.time.LocalDateTime;
import java.util.List;

public record AppointmentResponseDTO(
    Long id,
    String title,
    String theme,
    String studentName,
    UserSummaryDTO advisor,
    UserSummaryDTO coAdvisor,
    LocalDateTime start,
    LocalDateTime end,
    Long slotId,
    String overallStatus,
    List<ParticipantResponseDTO> participants,
    List<UserSummaryDTO> colleagues
) {}
