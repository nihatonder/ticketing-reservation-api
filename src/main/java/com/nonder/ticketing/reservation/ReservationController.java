package com.nonder.ticketing.reservation;

import com.nonder.ticketing.reservation.dto.ReservationRequest;
import com.nonder.ticketing.reservation.dto.ReservationResponse;
import com.nonder.ticketing.user.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api")
@PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN')")
@RequiredArgsConstructor
public class ReservationController {

    private final ReservationService reservationService;

    @PostMapping("/events/{eventId}/reservations")
    @ResponseStatus(HttpStatus.CREATED)
    public ReservationResponse reserve(@PathVariable Long eventId,
                                       @RequestHeader("Idempotency-Key") UUID idempotencyKey,
                                       @Valid @RequestBody ReservationRequest request,
                                       CurrentUser user) {
        return reservationService.reserve(eventId, request, idempotencyKey, user);
    }

    @PostMapping("/reservations/{id}/confirm")
    public ReservationResponse confirm(@PathVariable Long id, CurrentUser user) {
        return reservationService.confirm(id, user);
    }

    @PostMapping("/reservations/{id}/cancel")
    public ReservationResponse cancel(@PathVariable Long id, CurrentUser user) {
        return reservationService.cancel(id, user);
    }
}