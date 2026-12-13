package com.nonder.ticketing.user;

import com.nonder.ticketing.exception.ForbiddenException;
import com.nonder.ticketing.security.JwtConfig;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Set;
import java.util.stream.Collectors;

public record CurrentUser(Long id, Set<Role> roles) {

    static CurrentUser from(Jwt jwt) {
        Set<Role> roles = jwt.getClaimAsStringList(JwtConfig.ROLES_CLAIM).stream()
                .map(Role::valueOf)
                .collect(Collectors.toUnmodifiableSet());
        return new CurrentUser(Long.valueOf(jwt.getSubject()), roles);
    }

    public boolean isAdmin() {
        return roles.contains(Role.ADMIN);
    }

    public void requireOwnerOrAdmin(Long ownerId) {
        if (!isAdmin() && !id.equals(ownerId)) {
            throw new ForbiddenException("You do not have access to this resource");
        }
    }
}