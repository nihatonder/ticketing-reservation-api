package com.nonder.ticketing.user;

import com.nonder.ticketing.audit.AuditAction;
import com.nonder.ticketing.audit.AuditService;
import com.nonder.ticketing.exception.BadRequestException;
import com.nonder.ticketing.exception.ConflictException;
import com.nonder.ticketing.exception.NotFoundException;
import com.nonder.ticketing.exception.UnauthorizedException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private static final int BCRYPT_MAX_BYTES = 72;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    @Transactional
    public UserResponse register(String email, String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
            throw new BadRequestException("Password is too long");
        }
        UserEntity user = new UserEntity(normalize(email), passwordEncoder.encode(password), Role.CUSTOMER);
        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("Email is already registered");
        }
        auditService.record(user.getId(), AuditAction.USER_REGISTERED, user.getId());
        return toResponse(user);
    }

    @Transactional
    public UserResponse authenticate(String email, String password) {
        UserEntity user = userRepository.findByEmail(normalize(email))
                .filter(found -> passwordEncoder.matches(password, found.getPasswordHash()))
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));
        user.recordLogin();
        auditService.record(user.getId(), AuditAction.USER_LOGGED_IN, user.getId());
        return toResponse(user);
    }

    public UserResponse get(Long id) {
        return userRepository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new NotFoundException("User not found: " + id));
    }

    private String normalize(String email) {
        return email.toLowerCase(Locale.ROOT);
    }

    private UserResponse toResponse(UserEntity user) {
        return new UserResponse(user.getId(), user.getEmail(), Set.copyOf(user.getRoles()), user.getCreatedAt());
    }
}