package com.nonder.ticketing.auth;

import com.nonder.ticketing.auth.dto.LoginRequest;
import com.nonder.ticketing.auth.dto.RefreshRequest;
import com.nonder.ticketing.auth.dto.RegisterRequest;
import com.nonder.ticketing.auth.dto.TokenResponse;
import com.nonder.ticketing.user.UserService;
import com.nonder.ticketing.user.UserResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserService userService;
    private final TokenService tokenService;

    public UserResponse register(RegisterRequest request) {
        return userService.register(request.email(), request.password());
    }

    public TokenResponse login(LoginRequest request) {
        UserResponse user = userService.authenticate(request.email(), request.password());
        return tokenService.createTokens(user);
    }

    public TokenResponse refresh(RefreshRequest request) {
        Long userId = tokenService.readUserId(request.refreshToken());
        return tokenService.createTokens(userService.get(userId));
    }
}