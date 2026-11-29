package com.br.app.repositories;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.br.app.entities.AppointmentParticipant;
import com.br.app.entities.AppointmentStatus;

public interface AppointmentParticipantRepository extends JpaRepository<AppointmentParticipant, Long> {

    Optional<AppointmentParticipant> findByAppointmentIdAndUserEmailIgnoreCase(Long appointmentId, String email);

    @Query("""
        SELECT COUNT(p) > 0
        FROM AppointmentParticipant p
        WHERE p.user.id = :userId
          AND p.status IN :statuses
          AND p.appointment.startAt < :endAt
          AND p.appointment.endAt > :startAt
        """)
    boolean existsBlockingOverlap(
        @Param("userId") Long userId,
        @Param("startAt") LocalDateTime startAt,
        @Param("endAt") LocalDateTime endAt,
        @Param("statuses") Collection<AppointmentStatus> statuses
    );

    @Query("""
        SELECT COUNT(p) > 0
        FROM AppointmentParticipant p
        WHERE p.user.id = :userId
          AND p.status IN :statuses
          AND p.appointment.id <> :appointmentId
          AND p.appointment.startAt < :endAt
          AND p.appointment.endAt > :startAt
        """)
    boolean existsBlockingOverlapExcluding(
        @Param("userId") Long userId,
        @Param("startAt") LocalDateTime startAt,
        @Param("endAt") LocalDateTime endAt,
        @Param("appointmentId") Long appointmentId,
        @Param("statuses") Collection<AppointmentStatus> statuses
    );

    @Query("""
        SELECT p FROM AppointmentParticipant p
        JOIN FETCH p.appointment a
        WHERE p.user.id IN :userIds
          AND p.status IN :statuses
          AND a.startAt < :endAt
          AND a.endAt > :startAt
        """)
    List<AppointmentParticipant> findBlockingInPeriod(
        @Param("userIds") Collection<Long> userIds,
        @Param("startAt") LocalDateTime startAt,
        @Param("endAt") LocalDateTime endAt,
        @Param("statuses") Collection<AppointmentStatus> statuses
    );
}
