package com.br.app.repositories;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.br.app.entities.AvailabilitySlot;

public interface AvailabilitySlotRepository extends JpaRepository<AvailabilitySlot, Long> {

    Optional<AvailabilitySlot> findByIdAndOwnerId(Long id, Long ownerId);

    @Query("""
        SELECT s FROM AvailabilitySlot s
        WHERE s.owner.id = :ownerId
          AND s.startAt >= :from
          AND s.startAt < :to
        ORDER BY s.startAt ASC
        """)
    List<AvailabilitySlot> findByOwnerInPeriod(
        @Param("ownerId") Long ownerId,
        @Param("from") LocalDateTime from,
        @Param("to") LocalDateTime to
    );
}
