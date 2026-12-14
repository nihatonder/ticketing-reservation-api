package com.nonder.ticketing.event;

import com.nonder.ticketing.audit.AuditAction;
import com.nonder.ticketing.audit.AuditService;
import com.nonder.ticketing.event.dto.EventRequest;
import com.nonder.ticketing.event.dto.EventResponse;
import com.nonder.ticketing.exception.BadRequestException;
import com.nonder.ticketing.exception.ConflictException;
import com.nonder.ticketing.exception.NotFoundException;
import com.nonder.ticketing.user.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EventService {

    private static final Instant MAX_DATE = Instant.parse("9999-12-31T00:00:00Z");

    private final EventRepository eventRepository;
    private final ReservedSeats reservedSeats;
    private final AuditService auditService;

    @Transactional
    public EventResponse create(EventRequest request, CurrentUser user) {
        validateDates(request);
        EventEntity event = new EventEntity(user.id(), request.title(), request.venue(),
                request.startsAt(), request.endsAt(), request.capacity());
        eventRepository.save(event);
        auditService.record(user.id(), AuditAction.EVENT_CREATED, event.getId());
        return toResponse(event);
    }

    @Transactional
    public EventResponse update(Long id, EventRequest request, CurrentUser user) {
        validateDates(request);
        EventEntity event = lockEvent(id);
        user.requireOwnerOrAdmin(event.getOwnerId());
        if (request.capacity() < reservedSeats.countReservedSeats(id)) {
            throw new ConflictException("Capacity cannot be lower than the reserved seats");
        }
        event.update(request.title(), request.venue(),
                request.startsAt(), request.endsAt(), request.capacity());
        auditService.record(user.id(), AuditAction.EVENT_UPDATED, id);
        return toResponse(event);
    }

    @Transactional
    public EventResponse publish(Long id, CurrentUser user) {
        EventEntity event = findEvent(id);
        user.requireOwnerOrAdmin(event.getOwnerId());
        event.publish();
        auditService.record(user.id(), AuditAction.EVENT_PUBLISHED, id);
        return toResponse(event);
    }

    // Prevents other transactions to reserve a seat by locking the event
    @Transactional(propagation = Propagation.MANDATORY)
    public EventResponse getForUpdate(Long id) {
        return toResponse(lockEvent(id));
    }

    public List<EventResponse> list(Long ownerId, CurrentUser user) {
        if (ownerId != null) {
            user.requireOwnerOrAdmin(ownerId);
            return toResponses(eventRepository.findByOwnerId(ownerId));
        }
        return toResponses(user.isAdmin()
                ? eventRepository.findAll()
                : eventRepository.findByOwnerId(user.id()));
    }

    public List<EventResponse> findPublic(Instant from, Instant to, String query) {
        Instant start = from == null ? Instant.EPOCH : from;
        Instant end = to == null ? MAX_DATE : to;
        String pattern = "%" + (query == null ? "" : query.toLowerCase(Locale.ROOT)) + "%";
        return toResponses(eventRepository.findPublished(start, end, pattern));
    }

    private EventEntity findEvent(Long id) {
        return eventRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Event not found: " + id));
    }

    private EventEntity lockEvent(Long id) {
        return eventRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new NotFoundException("Event not found: " + id));
    }

    private void validateDates(EventRequest request) {
        if (!request.endsAt().isAfter(request.startsAt())) {
            throw new BadRequestException("endsAt must be after startsAt");
        }
    }

    private List<EventResponse> toResponses(List<EventEntity> events) {
        return events.stream().map(this::toResponse).toList();
    }

    private EventResponse toResponse(EventEntity event) {
        return new EventResponse(event.getId(), event.getOwnerId(), event.getTitle(),
                event.getVenue(), event.getStartsAt(), event.getEndsAt(),
                event.getCapacity(), event.isPublished());
    }
}