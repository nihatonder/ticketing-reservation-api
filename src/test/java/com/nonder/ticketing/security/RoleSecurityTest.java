package com.nonder.ticketing.security;

import com.jayway.jsonpath.JsonPath;
import com.nonder.ticketing.auth.AuthService;
import com.nonder.ticketing.auth.dto.LoginRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Logs in with the seed users and calls the API with their real tokens. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RoleSecurityTest {

    private static final String ADMIN = "admin@ticketing.com";
    private static final String ORGANIZER = "organizer@ticketing.com";
    private static final String CUSTOMER = "customer@ticketing.com";
    private static final String PASSWORD = "Password123";

    private static final int ADMIN_ID = 1;
    private static final int ORGANIZER_ID = 2;

    private static final String EVENT = """
            {
              "title": "Jazz Night",
              "venue": "Istanbul",
              "startsAt": "2099-01-01T18:00:00Z",
              "endsAt": "2099-01-01T21:00:00Z",
              "capacity": 10
            }
            """;
    private static final String RESERVATION = """
            {"seats": 1}
            """;

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AuthService authService;

    @ParameterizedTest
    @CsvSource({
            "POST, /api/events",
            "PUT,  /api/events/1",
            "POST, /api/events/1/publish",
            "GET,  /api/events",
            "POST, /api/events/1/reservations",
            "POST, /api/reservations/1/confirm",
            "POST, /api/reservations/1/cancel"
    })
    void testRequestsWithoutATokenAreRejected(String method, String path) throws Exception {
        mockMvc.perform(request(HttpMethod.valueOf(method), path)).andExpect(status().isUnauthorized());
    }

    @Test
    void testMissingTokenReturnsAProblemDetail() throws Exception {
        mockMvc.perform(request(HttpMethod.GET, "/api/events"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().exists(HttpHeaders.WWW_AUTHENTICATE))
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("A valid access token is required"));
    }

    @Test
    void testInvalidTokenReturnsAProblemDetail() throws Exception {
        mockMvc.perform(request(HttpMethod.GET, "/api/events").header(HttpHeaders.AUTHORIZATION, "Bearer invalid"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("A valid access token is required"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/events", "/actuator/metrics"})
    void testWrongRoleReturnsAProblemDetail(String path) throws Exception {
        send(CUSTOMER, HttpMethod.GET, path)
                .andExpect(status().isForbidden())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("You do not have the required role"));
    }

    @Test
    void testPublicEventsDoNotNeedAToken() throws Exception {
        mockMvc.perform(request(HttpMethod.GET, "/api/events/public")).andExpect(status().isOk());
    }

    @Test
    void testRefreshTokenCannotBeUsedToCallTheApi() throws Exception {
        String refreshToken = authService.login(new LoginRequest(ADMIN, PASSWORD)).refreshToken();

        mockMvc.perform(request(HttpMethod.GET, "/api/events")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + refreshToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void testCustomerCannotManageEvents() throws Exception {
        int eventId = createEvent(ORGANIZER);

        send(CUSTOMER, HttpMethod.POST, "/api/events", EVENT).andExpect(status().isForbidden());
        send(CUSTOMER, HttpMethod.PUT, "/api/events/" + eventId, EVENT).andExpect(status().isForbidden());
        send(CUSTOMER, HttpMethod.POST, "/api/events/" + eventId + "/publish").andExpect(status().isForbidden());
        send(CUSTOMER, HttpMethod.GET, "/api/events").andExpect(status().isForbidden());
    }

    @Test
    void testOrganizerCannotUseReservations() throws Exception {
        int eventId = createPublishedEvent(ORGANIZER);
        int reservationId = reserve(CUSTOMER, eventId);

        send(ORGANIZER, HttpMethod.POST, "/api/events/" + eventId + "/reservations", RESERVATION)
                .andExpect(status().isForbidden());
        send(ORGANIZER, HttpMethod.POST, "/api/reservations/" + reservationId + "/confirm")
                .andExpect(status().isForbidden());
        send(ORGANIZER, HttpMethod.POST, "/api/reservations/" + reservationId + "/cancel")
                .andExpect(status().isForbidden());
    }

    @Test
    void testOrganizerCanManageOnlyOwnEvents() throws Exception {
        int ownEvent = createEvent(ORGANIZER);
        int adminEvent = createEvent(ADMIN);

        send(ORGANIZER, HttpMethod.PUT, "/api/events/" + ownEvent, EVENT).andExpect(status().isOk());
        send(ORGANIZER, HttpMethod.POST, "/api/events/" + ownEvent + "/publish").andExpect(status().isOk());

        send(ORGANIZER, HttpMethod.PUT, "/api/events/" + adminEvent, EVENT).andExpect(status().isForbidden());
        send(ORGANIZER, HttpMethod.POST, "/api/events/" + adminEvent + "/publish").andExpect(status().isForbidden());
    }

    @Test
    void testOrganizerCanListOnlyOwnEvents() throws Exception {
        int ownEvent = createEvent(ORGANIZER);
        createEvent(ADMIN);

        send(ORGANIZER, HttpMethod.GET, "/api/events")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(ownEvent));
        send(ORGANIZER, HttpMethod.GET, "/api/events?ownerId=" + ADMIN_ID).andExpect(status().isForbidden());
    }

    @Test
    void testCustomerCanUseOnlyOwnReservations() throws Exception {
        int eventId = createPublishedEvent(ORGANIZER);
        int ownReservation = reserve(CUSTOMER, eventId);
        int adminReservation = reserve(ADMIN, eventId);

        send(CUSTOMER, HttpMethod.POST, "/api/reservations/" + ownReservation + "/confirm").andExpect(status().isOk());
        send(CUSTOMER, HttpMethod.POST, "/api/reservations/" + ownReservation + "/cancel").andExpect(status().isOk());

        send(CUSTOMER, HttpMethod.POST, "/api/reservations/" + adminReservation + "/confirm")
                .andExpect(status().isForbidden());
        send(CUSTOMER, HttpMethod.POST, "/api/reservations/" + adminReservation + "/cancel")
                .andExpect(status().isForbidden());
    }

    @Test
    void testAdminCanUseEverything() throws Exception {
        int eventId = createEvent(ORGANIZER);

        send(ADMIN, HttpMethod.PUT, "/api/events/" + eventId, EVENT).andExpect(status().isOk());
        send(ADMIN, HttpMethod.POST, "/api/events/" + eventId + "/publish").andExpect(status().isOk());
        send(ADMIN, HttpMethod.GET, "/api/events?ownerId=" + ORGANIZER_ID)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        int reservationId = reserve(CUSTOMER, eventId);
        send(ADMIN, HttpMethod.POST, "/api/reservations/" + reservationId + "/confirm").andExpect(status().isOk());
        send(ADMIN, HttpMethod.POST, "/api/reservations/" + reservationId + "/cancel").andExpect(status().isOk());
    }

    private int createEvent(String email) throws Exception {
        return readId(send(email, HttpMethod.POST, "/api/events", EVENT));
    }

    private int createPublishedEvent(String email) throws Exception {
        int eventId = createEvent(email);
        send(email, HttpMethod.POST, "/api/events/" + eventId + "/publish").andExpect(status().isOk());
        return eventId;
    }

    private int reserve(String email, int eventId) throws Exception {
        return readId(send(email, HttpMethod.POST, "/api/events/" + eventId + "/reservations", RESERVATION));
    }

    private int readId(ResultActions result) throws Exception {
        String body = result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private ResultActions send(String email, HttpMethod method, String path) throws Exception {
        return mockMvc.perform(authenticatedRequest(email, method, path));
    }

    private ResultActions send(String email, HttpMethod method, String path, String body) throws Exception {
        return mockMvc.perform(authenticatedRequest(email, method, path)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private MockHttpServletRequestBuilder authenticatedRequest(String email, HttpMethod method, String path) {
        String accessToken = authService.login(new LoginRequest(email, PASSWORD)).accessToken();
        return request(method, path)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .header("Idempotency-Key", UUID.randomUUID());
    }
}