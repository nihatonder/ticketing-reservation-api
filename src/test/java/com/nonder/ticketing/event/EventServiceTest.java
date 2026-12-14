package com.nonder.ticketing.event;

import com.nonder.ticketing.audit.AuditService;
import com.nonder.ticketing.event.dto.EventRequest;
import com.nonder.ticketing.exception.BadRequestException;
import com.nonder.ticketing.exception.ConflictException;
import com.nonder.ticketing.exception.ForbiddenException;
import com.nonder.ticketing.exception.NotFoundException;
import com.nonder.ticketing.user.CurrentUser;
import com.nonder.ticketing.user.Role;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventServiceTest {

    private static final Long EVENT_ID = 1L;
    private static final CurrentUser OWNER = new CurrentUser(2L, Set.of(Role.ORGANIZER));
    private static final CurrentUser OTHER_ORGANIZER = new CurrentUser(99L, Set.of(Role.ORGANIZER));
    private static final Instant STARTS_AT = Instant.parse("2099-01-01T18:00:00Z");
    private static final Instant ENDS_AT = Instant.parse("2099-01-01T21:00:00Z");

    @Mock
    private EventRepository eventRepository;
    @Mock
    private ReservedSeats reservedSeats;
    @Mock
    private AuditService auditService;
    @InjectMocks
    private EventService eventService;

    @Test
    void testEventMustEndAfterItStarts() {
        EventRequest endsBeforeStart = new EventRequest("Jazz Night", "Istanbul", ENDS_AT, STARTS_AT, 10);
        EventRequest endsAtStart = new EventRequest("Jazz Night", "Istanbul", STARTS_AT, STARTS_AT, 10);

        assertThatThrownBy(() -> eventService.create(endsBeforeStart, OWNER)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> eventService.create(endsAtStart, OWNER)).isInstanceOf(BadRequestException.class);
        verifyNoInteractions(eventRepository);
    }

    @Test
    void testCapacityCannotBeLowerThanTheReservedSeats() {
        EventEntity event = existingEvent();
        when(reservedSeats.countReservedSeats(EVENT_ID)).thenReturn(8L);

        assertThatThrownBy(() -> eventService.update(EVENT_ID, requestWithCapacity(7), OWNER))
                .isInstanceOf(ConflictException.class);
        assertThat(event.getCapacity()).isEqualTo(10);

        eventService.update(EVENT_ID, requestWithCapacity(8), OWNER);
        assertThat(event.getCapacity()).isEqualTo(8);
    }

    @Test
    void testOtherOrganizerCannotUpdateTheEvent() {
        EventEntity event = existingEvent();

        assertThatThrownBy(() -> eventService.update(EVENT_ID, requestWithCapacity(20), OTHER_ORGANIZER))
                .isInstanceOf(ForbiddenException.class);
        assertThat(event.getCapacity()).isEqualTo(10);
    }

    @Test
    void testUnknownEventIsNotFound() {
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> eventService.publish(EVENT_ID, OWNER)).isInstanceOf(NotFoundException.class);
    }

    private EventEntity existingEvent() {
        EventEntity event = new EventEntity(OWNER.id(), "Jazz Night", "Istanbul", STARTS_AT, ENDS_AT, 10);
        when(eventRepository.findByIdForUpdate(EVENT_ID)).thenReturn(Optional.of(event));
        return event;
    }

    private static EventRequest requestWithCapacity(int capacity) {
        return new EventRequest("Jazz Night", "Istanbul", STARTS_AT, ENDS_AT, capacity);
    }
}