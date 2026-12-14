package com.nonder.ticketing.audit;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum AuditAction {

    USER_REGISTERED("USER"),
    USER_LOGGED_IN("USER"),
    EVENT_CREATED("EVENT"),
    EVENT_UPDATED("EVENT"),
    EVENT_PUBLISHED("EVENT"),
    RESERVATION_CREATED("RESERVATION"),
    RESERVATION_CONFIRMED("RESERVATION"),
    RESERVATION_CANCELLED("RESERVATION");

    private final String resourceType;
}