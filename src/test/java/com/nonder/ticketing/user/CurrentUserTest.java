package com.nonder.ticketing.user;

import com.nonder.ticketing.exception.ForbiddenException;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CurrentUserTest {

    private static final Long OTHER_USER_ID = 99L;

    private final CurrentUser admin = new CurrentUser(1L, Set.of(Role.ADMIN));
    private final CurrentUser organizer = new CurrentUser(2L, Set.of(Role.ORGANIZER));

    @Test
    void testOwnerHasAccess() {
        assertThatCode(() -> organizer.requireOwnerOrAdmin(organizer.id())).doesNotThrowAnyException();
    }

    @Test
    void testOtherUserHasNoAccess() {
        assertThatThrownBy(() -> organizer.requireOwnerOrAdmin(OTHER_USER_ID)).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void testAdminHasAccessToEverything() {
        assertThatCode(() -> admin.requireOwnerOrAdmin(OTHER_USER_ID)).doesNotThrowAnyException();
    }
}