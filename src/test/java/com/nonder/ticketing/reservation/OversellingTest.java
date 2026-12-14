package com.nonder.ticketing.reservation;

import com.nonder.ticketing.event.EventService;
import com.nonder.ticketing.event.dto.EventRequest;
import com.nonder.ticketing.exception.ConflictException;
import com.nonder.ticketing.reservation.dto.ReservationRequest;
import com.nonder.ticketing.user.CurrentUser;
import com.nonder.ticketing.user.Role;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class OversellingTest {

    private static final CurrentUser ORGANIZER = new CurrentUser(2L, Set.of(Role.ORGANIZER));
    private static final CurrentUser CUSTOMER = new CurrentUser(3L, Set.of(Role.CUSTOMER));
    private static final int CAPACITY = 10;

    @Autowired
    private EventService eventService;
    @Autowired
    private ReservationService reservationService;
    @Autowired
    private ReservationRepository reservationRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Long eventId;

    @BeforeEach
    void createPublishedEvent() {
        eventId = eventService.create(eventWithCapacity(CAPACITY), ORGANIZER).id();
        eventService.publish(eventId, ORGANIZER);
    }

    @AfterEach
    void deleteTestData() {
        jdbcTemplate.update("DELETE FROM idempotency_key");
        jdbcTemplate.update("DELETE FROM reservation");
        jdbcTemplate.update("DELETE FROM event");
    }

    @Test
    void testFiftyParallelRequestsCannotOversell() throws Exception {
        List<Boolean> results = runInParallel(Collections.nCopies(50, () -> reserve(1)));

        assertThat(results).filteredOn(succeeded -> succeeded).hasSize(CAPACITY);
        assertThat(reservationRepository.countReservedSeats(eventId)).isEqualTo(CAPACITY);
    }

    @RepeatedTest(10)
    void testCancelledReservationIsNeverConfirmedInParallel() throws Exception {
        Long id = reservationService.reserve(eventId, new ReservationRequest(1), UUID.randomUUID(), CUSTOMER).id();

        runInParallel(List.of(
                () -> succeeds(() -> reservationService.confirm(id, CUSTOMER)),
                () -> succeeds(() -> reservationService.cancel(id, CUSTOMER))));

        assertThat(reservationRepository.findById(id).orElseThrow().getStatus())
                .isEqualTo(ReservationStatus.CANCELLED);
    }

    @Test
    void testCancellingFreesTheSeats() {
        Long id = reservationService.reserve(
                eventId, new ReservationRequest(CAPACITY), UUID.randomUUID(), CUSTOMER).id();
        assertThat(reserve(1)).isFalse();

        reservationService.cancel(id, CUSTOMER);

        assertThat(reserve(1)).isTrue();
    }

    @Test
    void testCapacityCannotDropBelowReservedSeats() {
        reserve(8);

        assertThatThrownBy(() -> eventService.update(eventId, eventWithCapacity(7), ORGANIZER))
                .isInstanceOf(ConflictException.class);
        assertThat(eventService.update(eventId, eventWithCapacity(8), ORGANIZER).capacity()).isEqualTo(8);
    }

    private boolean reserve(int seats) {
        return succeeds(() -> reservationService.reserve(
                eventId, new ReservationRequest(seats), UUID.randomUUID(), CUSTOMER));
    }

    private static boolean succeeds(Runnable action) {
        try {
            action.run();
            return true;
        } catch (ConflictException e) {
            return false;
        }
    }

    private static List<Boolean> runInParallel(List<Callable<Boolean>> tasks) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newFixedThreadPool(tasks.size())) {
            List<Future<Boolean>> futures = new ArrayList<>();
            for (Callable<Boolean> task : tasks) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return task.call();
                }));
            }
            start.countDown();

            List<Boolean> results = new ArrayList<>();
            for (Future<Boolean> future : futures) {
                results.add(future.get());
            }
            return results;
        }
    }

    private static EventRequest eventWithCapacity(int capacity) {
        Instant startsAt = Instant.now().plus(Duration.ofDays(30));
        return new EventRequest("Jazz Night", "Istanbul", startsAt, startsAt.plus(Duration.ofHours(3)), capacity);
    }
}