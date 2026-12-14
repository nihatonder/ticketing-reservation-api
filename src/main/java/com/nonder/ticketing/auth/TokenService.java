package com.nonder.ticketing.auth;

import com.nonder.ticketing.auth.dto.TokenResponse;
import com.nonder.ticketing.exception.UnauthorizedException;
import com.nonder.ticketing.security.JwtConfig;
import com.nonder.ticketing.security.JwtProperties;
import com.nonder.ticketing.security.TokenType;
import com.nonder.ticketing.user.UserResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

@Service
@RequiredArgsConstructor
class TokenService {

    private final JwtEncoder jwtEncoder;
    private final JwtDecoder refreshTokenDecoder;
    private final JwtProperties properties;

    TokenResponse createTokens(UserResponse user) {
        return new TokenResponse(
                createToken(user, TokenType.ACCESS, properties.accessTokenTtl()),
                createToken(user, TokenType.REFRESH, properties.refreshTokenTtl()));
    }

    Long readUserId(String refreshToken) {
        try {
            return Long.valueOf(Objects.requireNonNull(refreshTokenDecoder.decode(refreshToken).getSubject()));
        } catch (JwtException e) {
            throw new UnauthorizedException("Invalid or expired refresh token");
        }
    }

    private String createToken(UserResponse user, TokenType type, Duration ttl) {
        Instant now = Instant.now();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .subject(user.id().toString())
                .issuedAt(now)
                .expiresAt(now.plus(ttl))
                .claim(JwtConfig.TYPE_CLAIM, type.name());
        if (type == TokenType.ACCESS) {
            claims.claim(JwtConfig.ROLES_CLAIM, user.roles().stream().map(Enum::name).toList());
        }
        return jwtEncoder.encode(JwtEncoderParameters.from(claims.build())).getTokenValue();
    }
}