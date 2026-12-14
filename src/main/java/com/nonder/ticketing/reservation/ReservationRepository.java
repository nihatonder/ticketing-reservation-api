package com.nonder.ticketing.reservation;

import com.nonder.ticketing.event.ReservedSeats;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

interface ReservationRepository extends JpaRepository<ReservationEntity, Long>, ReservedSeats {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ReservationEntity r where r.id = :id")
    Optional<ReservationEntity> findByIdForUpdate(@Param("id") Long id);

    @Override
    @Query("""
            select coalesce(sum(r.seats), 0) from ReservationEntity r
            where r.eventId = :eventId
              and r.status in (ReservationStatus.PENDING, ReservationStatus.CONFIRMED)
            """)
    long countReservedSeats(@Param("eventId") Long eventId);
}