package com.nonder.ticketing.reservation;

import com.nonder.ticketing.event.EventService;
import com.nonder.ticketing.event.dto.EventRequest;
import com.nonder.ticketing.exception.ConflictException;
import com.nonder.ticketing.reservation.dto.ReservationRequest;
import com.nonder.ticketing.reservation.dto.ReservationResponse;
import com.nonder.ticketing.user.CurrentUser;
import com.nonder.ticketing.user.Role;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class IdempotencyTest {

    private static final CurrentUser ADMIN = new CurrentUser(1L, Set.of(Role.ADMIN));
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

    private final UUID key = UUID.randomUUID();
    private Long eventId;

    @BeforeEach
    void createPublishedEvent() {
        Instant startsAt = Instant.now().plus(Duration.ofDays(30));
        EventRequest request = new EventRequest(
                "Jazz Night", "Istanbul", startsAt, startsAt.plus(Duration.ofHours(3)), CAPACITY);
        eventId = eventService.create(request, ORGANIZER).id();
        eventService.publish(eventId, ORGANIZER);
    }

    @AfterEach
    void deleteTestData() {
        jdbcTemplate.update("DELETE FROM idempotency_key");
        jdbcTemplate.update("DELETE FROM reservation");
        jdbcTemplate.update("DELETE FROM event");
    }

    @Test
    void testSameKeyReturnsTheSameReservation() {
        ReservationResponse first = reserve(2, key, CUSTOMER);
        ReservationResponse second = reserve(2, key, CUSTOMER);

        assertThat(second.id()).isEqualTo(first.id());
        assertThat(reservationRepository.countReservedSeats(eventId)).isEqualTo(2);
    }

    @Test
    void testParallelRequestsWithTheSameKeyCreateOneReservation() throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        Set<Long> ids = new HashSet<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(20)) {
            List<Future<Long>> futures = new ArrayList<>();
            for (int i = 0; i < 20; i++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return reserve(1, key, CUSTOMER).id();
                }));
            }
            start.countDown();
            for (Future<Long> future : futures) {
                ids.add(future.get());
            }
        }

        assertThat(ids).hasSize(1);
        assertThat(reservationRepository.countReservedSeats(eventId)).isEqualTo(1);
    }

    @Test
    void testSameKeyWorksWhenTheEventIsFull() {
        Long id = reserve(CAPACITY, key, CUSTOMER).id();

        assertThat(reserve(CAPACITY, key, CUSTOMER).id()).isEqualTo(id);
    }

    @Test
    void testSameKeyWithDifferentSeatsIsRejected() {
        reserve(2, key, CUSTOMER);

        assertThatThrownBy(() -> reserve(3, key, CUSTOMER)).isInstanceOf(ConflictException.class);
    }

    @Test
    void testUsersDoNotShareKeys() {
        Long first = reserve(2, key, CUSTOMER).id();

        assertThat(reserve(2, key, ADMIN).id()).isNotEqualTo(first);
    }

    @Test
    void testFailedRequestDoesNotUseUpTheKey() {
        Long blocking = reserve(CAPACITY, UUID.randomUUID(), CUSTOMER).id();
        assertThatThrownBy(() -> reserve(1, key, CUSTOMER)).isInstanceOf(ConflictException.class);

        reservationService.cancel(blocking, CUSTOMER);

        assertThat(reserve(1, key, CUSTOMER).status()).isEqualTo(ReservationStatus.PENDING);
    }

    @Test
    void testExpiredKeyCanBeUsedAgain() {
        Long first = reserve(2, key, CUSTOMER).id();
        jdbcTemplate.update("UPDATE idempotency_key SET ttl_seconds = -1");

        assertThat(reserve(3, key, CUSTOMER).id()).isNotEqualTo(first);
    }

    private ReservationResponse reserve(int seats, UUID idempotencyKey, CurrentUser user) {
        return reservationService.reserve(eventId, new ReservationRequest(seats), idempotencyKey, user);
    }
}