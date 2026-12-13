package com.nonder.ticketing.event;

import com.nonder.ticketing.event.dto.EventRequest;
import com.nonder.ticketing.event.dto.EventResponse;
import com.nonder.ticketing.exception.BadRequestException;
import com.nonder.ticketing.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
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

    @Transactional
    public EventResponse create(EventRequest request) {
        validateDates(request);
        EventEntity event = new EventEntity(request.title(), request.venue(),
                request.startsAt(), request.endsAt(), request.capacity());
        return toResponse(eventRepository.save(event));
    }

    @Transactional
    public EventResponse update(Long id, EventRequest request) {
        validateDates(request);
        EventEntity event = findEvent(id);
        event.update(request.title(), request.venue(),
                request.startsAt(), request.endsAt(), request.capacity());
        return toResponse(event);
    }

    @Transactional
    public EventResponse publish(Long id) {
        EventEntity event = findEvent(id);
        event.publish();
        return toResponse(event);
    }

    public EventResponse get(Long id) {
        return toResponse(findEvent(id));
    }

    public List<EventResponse> list(Long ownerId) {
        List<EventEntity> events = ownerId == null
                ? eventRepository.findAll()
                : eventRepository.findByOwnerId(ownerId);
        return events.stream().map(this::toResponse).toList();
    }

    public List<EventResponse> findPublic(Instant from, Instant to, String query) {
        Instant start = from == null ? Instant.EPOCH : from;
        Instant end = to == null ? MAX_DATE : to;
        String pattern = "%" + (query == null ? "" : query.toLowerCase(Locale.ROOT)) + "%";
        return eventRepository.findPublished(start, end, pattern).stream()
                .map(this::toResponse)
                .toList();
    }

    private EventEntity findEvent(Long id) {
        return eventRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Event not found: " + id));
    }

    private void validateDates(EventRequest request) {
        if (!request.endsAt().isAfter(request.startsAt())) {
            throw new BadRequestException("endsAt must be after startsAt");
        }
    }

    private EventResponse toResponse(EventEntity event) {
        return new EventResponse(event.getId(), event.getOwnerId(), event.getTitle(),
                event.getVenue(), event.getStartsAt(), event.getEndsAt(),
                event.getCapacity(), event.isPublished());
    }
}