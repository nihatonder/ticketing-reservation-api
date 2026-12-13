package com.nonder.ticketing.reservation;

import com.nonder.ticketing.event.EventService;
import com.nonder.ticketing.event.dto.EventResponse;
import com.nonder.ticketing.exception.ConflictException;
import com.nonder.ticketing.exception.NotFoundException;
import com.nonder.ticketing.reservation.dto.ReservationRequest;
import com.nonder.ticketing.reservation.dto.ReservationResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ReservationService {

    private final ReservationRepository reservationRepository;
    private final EventService eventService;

    @Transactional
    public ReservationResponse reserve(Long eventId, ReservationRequest request) {
        EventResponse event = eventService.get(eventId);
        if (!event.published()) {
            throw new ConflictException("Event is not published: " + eventId);
        }
        ReservationEntity reservation = new ReservationEntity(eventId, request.seats());
        return toResponse(reservationRepository.save(reservation));
    }

    @Transactional
    public ReservationResponse confirm(Long id) {
        ReservationEntity reservation = findReservation(id);
        reservation.confirm();
        return toResponse(reservation);
    }

    @Transactional
    public ReservationResponse cancel(Long id) {
        ReservationEntity reservation = findReservation(id);
        reservation.cancel();
        return toResponse(reservation);
    }

    private ReservationEntity findReservation(Long id) {
        return reservationRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Reservation not found: " + id));
    }

    private ReservationResponse toResponse(ReservationEntity reservation) {
        return new ReservationResponse(reservation.getId(), reservation.getEventId(),
                reservation.getUserId(), reservation.getStatus(),
                reservation.getSeats(), reservation.getCreatedAt());
    }
}