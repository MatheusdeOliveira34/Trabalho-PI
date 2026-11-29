package com.br.app.repositories;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.br.app.entities.AvailabilityResponse;

public interface AvailabilityResponseRepository extends JpaRepository<AvailabilityResponse, Long> {

    Optional<AvailabilityResponse> findBySlotIdAndProfessorId(Long slotId, Long professorId);

    @EntityGraph(attributePaths = "professor")
    List<AvailabilityResponse> findBySlotIdIn(Collection<Long> slotIds);

    @Query("""
        SELECT r FROM AvailabilityResponse r
        JOIN FETCH r.slot s
        WHERE r.professor.id = :professorId
          AND s.startAt >= :from
          AND s.startAt < :to
        ORDER BY s.startAt ASC
        """)
    List<AvailabilityResponse> findByProfessorInPeriod(
        @Param("professorId") Long professorId,
        @Param("from") LocalDateTime from,
        @Param("to") LocalDateTime to
    );
}
