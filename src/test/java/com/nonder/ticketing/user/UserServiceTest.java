package com.nonder.ticketing.user;

import com.nonder.ticketing.audit.AuditService;
import com.nonder.ticketing.exception.BadRequestException;
import com.nonder.ticketing.exception.ConflictException;
import com.nonder.ticketing.exception.UnauthorizedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    private static final String EMAIL = "new@ticketing.com";
    private static final String PASSWORD = "Password123";

    @Mock
    private UserRepository userRepository;
    @Mock
    private AuditService auditService;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(userRepository, passwordEncoder, auditService);
    }

    @Test
    void testRegisterSavesACustomerWithAHashedPassword() {
        userService.register("New@Ticketing.com", PASSWORD);

        ArgumentCaptor<UserEntity> saved = ArgumentCaptor.forClass(UserEntity.class);
        verify(userRepository).saveAndFlush(saved.capture());
        UserEntity user = saved.getValue();
        assertThat(user.getEmail()).isEqualTo(EMAIL);
        assertThat(user.getRoles()).containsExactly(Role.CUSTOMER);
        assertThat(user.getPasswordHash()).isNotEqualTo(PASSWORD);
        assertThat(passwordEncoder.matches(PASSWORD, user.getPasswordHash())).isTrue();
    }

    @Test
    void testRegisterRejectsAUsedEmail() {
        when(userRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThatThrownBy(() -> userService.register(EMAIL, PASSWORD)).isInstanceOf(ConflictException.class);
    }

    @Test
    void testRegisterRejectsAPasswordThatIsTooLongForBCrypt() {
        String password = "ş".repeat(37); // 37 characters, but 74 bytes

        assertThatThrownBy(() -> userService.register(EMAIL, password)).isInstanceOf(BadRequestException.class);
        verifyNoInteractions(userRepository);
    }

    @Test
    void testLoginWithTheRightPasswordSavesTheLoginTime() {
        UserEntity user = existingUser();

        userService.authenticate("New@Ticketing.com", PASSWORD);

        assertThat(user.getLastLoginAt()).isNotNull();
    }

    @Test
    void testLoginWithAWrongPasswordIsRejected() {
        UserEntity user = existingUser();

        assertThatThrownBy(() -> userService.authenticate(EMAIL, "wrong-password"))
                .isInstanceOf(UnauthorizedException.class);
        assertThat(user.getLastLoginAt()).isNull();
    }

    @Test
    void testLoginWithAnUnknownEmailIsRejected() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.authenticate(EMAIL, PASSWORD)).isInstanceOf(UnauthorizedException.class);
    }

    private UserEntity existingUser() {
        UserEntity user = new UserEntity(EMAIL, passwordEncoder.encode(PASSWORD), Role.CUSTOMER);
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        return user;
    }
}