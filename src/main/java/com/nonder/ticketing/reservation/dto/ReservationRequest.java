package com.nonder.ticketing.reservation.dto;

import jakarta.validation.constraints.Positive;

public record ReservationRequest(@Positive int seats) {
}