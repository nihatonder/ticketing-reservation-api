package com.nonder.ticketing.reservation.dto;

import com.nonder.ticketing.reservation.ReservationStatus;

import java.time.Instant;

public record ReservationResponse(
        Long id,
        Long eventId,
        Long userId,
        ReservationStatus status,
        int seats,
        Instant createdAt) {
}