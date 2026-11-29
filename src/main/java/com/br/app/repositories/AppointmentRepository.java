package com.br.app.repositories;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.br.app.entities.Appointment;
import com.br.app.entities.AppointmentStatus;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    Optional<Appointment> findByIdAndUserEmailIgnoreCase(Long id, String email);

    List<Appointment> findDistinctByParticipantsUserEmailIgnoreCaseOrderByStartAtAsc(String email);

    @Query("""
        SELECT a FROM Appointment a
        WHERE SIZE(a.participants) > 0
          AND NOT EXISTS (
            SELECT p FROM AppointmentParticipant p
            WHERE p.appointment = a
              AND p.status <> :accepted
          )
        ORDER BY a.startAt ASC
        """)
    List<Appointment> findFullyAccepted(@Param("accepted") AppointmentStatus accepted);

    List<Appointment> findBySlotIdIn(Collection<Long> slotIds);

    @Query("""
        SELECT a FROM Appointment a
        WHERE a.user.id = :ownerId
          AND a.startAt >= :from
          AND a.startAt < :to
        ORDER BY a.startAt ASC
        """)
    List<Appointment> findByOwnerInPeriod(
        @Param("ownerId") Long ownerId,
        @Param("from") LocalDateTime from,
        @Param("to") LocalDateTime to
    );
}
