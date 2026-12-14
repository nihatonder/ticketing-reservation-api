package com.nonder.ticketing.reservation;

import com.nonder.ticketing.audit.AuditAction;
import com.nonder.ticketing.audit.AuditService;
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
import tools.jackson.databind.json.JsonMapper;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ReservationService {

    private final ReservationRepository reservationRepository;
    private final EventService eventService;
    private final IdempotencyKeyRepository idempotencyKeyRepository;
    private final AuditService auditService;
    private final JsonMapper jsonMapper;

    @Transactional
    public ReservationResponse reserve(Long eventId, ReservationRequest request, UUID idempotencyKey, CurrentUser user) {
        EventResponse event = eventService.getForUpdate(eventId);
        String endpoint = "POST /api/events/" + eventId + "/reservations";

        Optional<IdempotencyKeyEntity> usedKey = findUsedKey(user.id(), idempotencyKey, endpoint);
        if (usedKey.isPresent()) {
            if (!usedKey.get().getRequestHash().equals(hash(request))) {
                throw new ConflictException("Idempotency-Key was already used with a different request");
            }
            return toResponse(findReservation(usedKey.get().getReservationId(), user));
        }

        if (!event.published()) {
            throw new ConflictException("Event is not published: " + eventId);
        }
        long reservedSeats = reservationRepository.countReservedSeats(eventId);
        if (reservedSeats + request.seats() > event.capacity()) {
            throw new ConflictException("Not enough seats available");
        }

        ReservationEntity reservation = new ReservationEntity(eventId, user.id(), request.seats());
        ReservationResponse response = toResponse(reservationRepository.save(reservation));
        idempotencyKeyRepository.save(new IdempotencyKeyEntity(
                user.id(), idempotencyKey, endpoint, hash(request), hash(response), response.id()));
        auditService.record(user.id(), AuditAction.RESERVATION_CREATED, response.id());
        return response;
    }

    @Transactional
    public ReservationResponse confirm(Long id, CurrentUser user) {
        ReservationEntity reservation = findReservation(id, user);
        reservation.confirm();
        auditService.record(user.id(), AuditAction.RESERVATION_CONFIRMED, id);
        return toResponse(reservation);
    }

    @Transactional
    public ReservationResponse cancel(Long id, CurrentUser user) {
        ReservationEntity reservation = findReservation(id, user);
        reservation.cancel();
        auditService.record(user.id(), AuditAction.RESERVATION_CANCELLED, id);
        return toResponse(reservation);
    }

    private Optional<IdempotencyKeyEntity> findUsedKey(Long userId, UUID key, String endpoint) {
        Optional<IdempotencyKeyEntity> usedKey =
                idempotencyKeyRepository.findByUserIdAndKeyAndEndpoint(userId, key, endpoint);
        if (usedKey.isPresent() && usedKey.get().isExpired()) {
            idempotencyKeyRepository.delete(usedKey.get());
            idempotencyKeyRepository.flush();
            return Optional.empty();
        }
        return usedKey;
    }

    private String hash(Object body) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(sha256.digest(jsonMapper.writeValueAsBytes(body)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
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