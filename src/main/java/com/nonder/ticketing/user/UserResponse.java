package com.nonder.ticketing.user;

import java.time.Instant;
import java.util.Set;

public record UserResponse(
        Long id,
        String email,
        Set<Role> roles,
        Instant createdAt) {
}