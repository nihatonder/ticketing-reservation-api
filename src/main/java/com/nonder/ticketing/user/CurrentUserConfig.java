package com.nonder.ticketing.user;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.context.annotation.RequestScope;

@Configuration
class CurrentUserConfig {

    /** Spring calls this method once per request, when the user is needed for the first time. */
    @Bean
    @RequestScope
    CurrentUser currentUser() {
        if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken token) {
            return CurrentUser.from(token.getToken());
        }
        throw new IllegalStateException("CurrentUser can only be used on endpoints that require login");
    }
}