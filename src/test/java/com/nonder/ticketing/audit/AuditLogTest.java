package com.nonder.ticketing.audit;

import com.nonder.ticketing.event.EventService;
import com.nonder.ticketing.event.dto.EventRequest;
import com.nonder.ticketing.exception.ConflictException;
import com.nonder.ticketing.reservation.ReservationService;
import com.nonder.ticketing.reservation.dto.ReservationRequest;
import com.nonder.ticketing.user.CurrentUser;
import com.nonder.ticketing.user.Role;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuditLogTest {

    private static final CurrentUser ORGANIZER = new CurrentUser(2L, Set.of(Role.ORGANIZER));
    private static final CurrentUser CUSTOMER = new CurrentUser(3L, Set.of(Role.CUSTOMER));

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private EventService eventService;
    @Autowired
    private ReservationService reservationService;
    @Autowired
    private AuditLogRepository auditLogRepository;
    @Autowired
    private TransactionTemplate transactionTemplate;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    @AfterEach
    void deleteTestData() {
        jdbcTemplate.update("DELETE FROM audit_log");
        jdbcTemplate.update("DELETE FROM idempotency_key");
        jdbcTemplate.update("DELETE FROM reservation");
        jdbcTemplate.update("DELETE FROM event");
    }

    @Test
    void testLoginIsRecordedWithIpAndUserAgent() throws Exception {
        login("Chrome");

        assertThat(auditLogRepository.findAll()).singleElement().satisfies(log -> {
            assertThat(log.getActorId()).isEqualTo(CUSTOMER.id());
            assertThat(log.getAction()).isEqualTo(AuditAction.USER_LOGGED_IN);
            assertThat(log.getResourceType()).isEqualTo("USER");
            assertThat(log.getResourceId()).isEqualTo(CUSTOMER.id());
            assertThat(log.getIp()).isEqualTo("127.0.0.1");
            assertThat(log.getUserAgent()).isEqualTo("Chrome");
            assertThat(log.getCreatedAt()).isNotNull();
        });
    }

    @Test
    void testLongUserAgentIsShortened() throws Exception {
        login("x".repeat(1000));

        assertThat(auditLogRepository.findAll()).singleElement()
                .satisfies(log -> assertThat(log.getUserAgent()).hasSize(255));
    }

    @Test
    void testEventAndReservationActionsAreRecorded() {
        Long eventId = createEvent();
        eventService.update(eventId, eventRequest(), ORGANIZER);
        eventService.publish(eventId, ORGANIZER);
        Long reservationId = reserve(eventId, UUID.randomUUID());
        reservationService.confirm(reservationId, CUSTOMER);
        reservationService.cancel(reservationId, CUSTOMER);

        assertThat(recordedActions()).containsExactlyInAnyOrder(
                AuditAction.EVENT_CREATED, AuditAction.EVENT_UPDATED, AuditAction.EVENT_PUBLISHED,
                AuditAction.RESERVATION_CREATED, AuditAction.RESERVATION_CONFIRMED,
                AuditAction.RESERVATION_CANCELLED);
    }

    @Test
    void testRetryWithTheSameKeyIsRecordedOnce() {
        Long eventId = createEvent();
        eventService.publish(eventId, ORGANIZER);
        UUID key = UUID.randomUUID();

        reserve(eventId, key);
        reserve(eventId, key);

        assertThat(recordedActions()).filteredOn(AuditAction.RESERVATION_CREATED::equals).hasSize(1);
    }

    @Test
    void testFailedActionIsNotRecorded() {
        Long eventId = createEvent();

        assertThatThrownBy(() -> reserve(eventId, UUID.randomUUID())).isInstanceOf(ConflictException.class);

        assertThat(recordedActions()).containsExactly(AuditAction.EVENT_CREATED);
    }

    @Test
    void testAuditLogIsRolledBackWithTheAction() {
        transactionTemplate.executeWithoutResult(transaction -> {
            createEvent();
            transaction.setRollbackOnly();
        });

        assertThat(recordedActions()).isEmpty();
    }

    private void login(String userAgent) throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .header(HttpHeaders.USER_AGENT, userAgent)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "customer@ticketing.com", "password": "Password123"}
                                """))
                .andExpect(status().isOk());
    }

    private Long createEvent() {
        return eventService.create(eventRequest(), ORGANIZER).id();
    }

    private Long reserve(Long eventId, UUID key) {
        return reservationService.reserve(eventId, new ReservationRequest(1), key, CUSTOMER).id();
    }

    private List<AuditAction> recordedActions() {
        return auditLogRepository.findAll().stream().map(AuditLogEntity::getAction).toList();
    }

    private static EventRequest eventRequest() {
        Instant startsAt = Instant.now().plus(Duration.ofDays(30));
        return new EventRequest("Jazz Night", "Istanbul", startsAt, startsAt.plus(Duration.ofHours(3)), 10);
    }
}