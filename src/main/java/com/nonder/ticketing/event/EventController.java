package com.nonder.ticketing.event;

import com.nonder.ticketing.event.dto.EventRequest;
import com.nonder.ticketing.event.dto.EventResponse;
import com.nonder.ticketing.user.CurrentUser;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/events")
@RequiredArgsConstructor
public class EventController {

    private final EventService eventService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public EventResponse create(@Valid @RequestBody EventRequest request, CurrentUser user) {
        return eventService.create(request, user);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public EventResponse update(@PathVariable Long id, @Valid @RequestBody EventRequest request, CurrentUser user) {
        return eventService.update(id, request, user);
    }

    @PostMapping("/{id}/publish")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public EventResponse publish(@PathVariable Long id, CurrentUser user) {
        return eventService.publish(id, user);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public List<EventResponse> list(@RequestParam(required = false) Long ownerId, CurrentUser user) {
        return eventService.list(ownerId, user);
    }

    @GetMapping("/public")
    @SecurityRequirements
    public List<EventResponse> findPublic(@RequestParam(required = false) Instant from,
                                          @RequestParam(required = false) Instant to,
                                          @RequestParam(required = false) String q) {
        return eventService.findPublic(from, to, q);
    }
}