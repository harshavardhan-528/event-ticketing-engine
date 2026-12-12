package com.harsha.ticketing.repository;

import com.harsha.ticketing.entity.Seat;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;

public interface SeatRepository extends JpaRepository<Seat, UUID> {
    List<Seat> findByEventIdOrderBySeatNumberAsc(UUID eventId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Seat s WHERE s.id = :id")
    Optional<Seat> findByIdWithPessimisticLock(@Param("id") UUID id);
}
