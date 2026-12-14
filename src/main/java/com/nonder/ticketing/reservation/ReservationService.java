package com.nonder.ticketing.reservation;

import com.nonder.ticketing.event.EventService;
import com.nonder.ticketing.event.dto.EventResponse;
import com.nonder.ticketing.exception.ConflictException;
import com.nonder.ticketing.exception.NotFoundException;
import com.nonder.ticketing.reservation.dto.ReservationRequest;
import com.nonder.ticketing.reservation.dto.ReservationResponse;
import com.nonder.ticketing.user.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ReservationService {

    private final ReservationRepository reservationRepository;
    private final EventService eventService;

    @Transactional
    public ReservationResponse reserve(Long eventId, ReservationRequest request, CurrentUser user) {
        EventResponse event = eventService.getForUpdate(eventId);
        if (!event.published()) {
            throw new ConflictException("Event is not published: " + eventId);
        }
        long reservedSeats = reservationRepository.countReservedSeats(eventId);
        if (reservedSeats + request.seats() > event.capacity()) {
            throw new ConflictException("Not enough seats available");
        }
        ReservationEntity reservation = new ReservationEntity(eventId, user.id(), request.seats());
        return toResponse(reservationRepository.save(reservation));
    }

    @Transactional
    public ReservationResponse confirm(Long id, CurrentUser user) {
        ReservationEntity reservation = findReservation(id, user);
        reservation.confirm();
        return toResponse(reservation);
    }

    @Transactional
    public ReservationResponse cancel(Long id, CurrentUser user) {
        ReservationEntity reservation = findReservation(id, user);
        reservation.cancel();
        return toResponse(reservation);
    }

    private ReservationEntity findReservation(Long id, CurrentUser user) {
        ReservationEntity reservation = reservationRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new NotFoundException("Reservation not found: " + id));
        user.requireOwnerOrAdmin(reservation.getUserId());
        return reservation;
    }

    private ReservationResponse toResponse(ReservationEntity reservation) {
        return new ReservationResponse(reservation.getId(), reservation.getEventId(),
                reservation.getUserId(), reservation.getStatus(),
                reservation.getSeats(), reservation.getCreatedAt());
    }
}