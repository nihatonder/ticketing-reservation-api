package com.nonder.ticketing.reservation;

import com.nonder.ticketing.exception.ConflictException;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "reservation")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class ReservationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long eventId;
    private Long userId;

    @Enumerated(EnumType.STRING)
    private ReservationStatus status;

    private int seats;
    private Instant createdAt;

    ReservationEntity(Long eventId, Long userId, int seats) {
        this.eventId = eventId;
        this.userId = userId;
        this.seats = seats;
        this.status = ReservationStatus.PENDING;
        this.createdAt = Instant.now();
    }

    void confirm() {
        if (status == ReservationStatus.CANCELLED) {
            throw new ConflictException("A cancelled reservation cannot be confirmed");
        }
        this.status = ReservationStatus.CONFIRMED;
    }

    void cancel() {
        this.status = ReservationStatus.CANCELLED;
    }
}