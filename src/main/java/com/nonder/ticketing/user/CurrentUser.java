package com.nonder.ticketing.user;

import com.nonder.ticketing.exception.ForbiddenException;
import com.nonder.ticketing.security.JwtConfig;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Set;
import java.util.stream.Collectors;

/** The logged-in user. Not final, because Spring creates a proxy of this class. */
public class CurrentUser {

    private final Long id;
    private final Set<Role> roles;

    public CurrentUser(Long id, Set<Role> roles) {
        this.id = id;
        this.roles = roles;
    }

    public static CurrentUser from(Jwt jwt) {
        Set<Role> roles = jwt.getClaimAsStringList(JwtConfig.ROLES_CLAIM).stream()
                .map(Role::valueOf)
                .collect(Collectors.toUnmodifiableSet());
        return new CurrentUser(Long.valueOf(jwt.getSubject()), roles);
    }

    public Long id() {
        return id;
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