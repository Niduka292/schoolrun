package com.schoolrun.app.service;

import com.schoolrun.app.dto.AuthDtos.*;
import com.schoolrun.app.enums.AccountStatus;
import com.schoolrun.app.enums.Role;
import com.schoolrun.app.exception.ConflictException;
import com.schoolrun.app.exception.UnauthorizedException;
import com.schoolrun.app.model.User;
import com.schoolrun.app.model.UserRole;
import com.schoolrun.app.model.UserRoleId;
import com.schoolrun.app.repository.UserRepository;
import com.schoolrun.app.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        jwtService = new JwtService("test-secret-key-for-auth-service-unit-tests-32b", 3600, 604800);
        authService = new AuthService(userRepository, passwordEncoder, jwtService);
    }

    @Test
    void registerHashesPasswordAndSupportsMultipleRoles() {
        RegisterRequest req = new RegisterRequest(
                "Kasun", "Perera", "Kasun@Example.lk", "+94771234567", "SecurePass123",
                Set.of(Role.VAN_OWNER, Role.DRIVER)
        );
        when(userRepository.existsByEmail("kasun@example.lk")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            if (u.getUserId() == null) {
                u.setUserId(10L);
            }
            return u;
        });

        AuthResponse response = authService.register(req);

        assertThat(response.accessToken()).isNotBlank();
        assertThat(response.user().email()).isEqualTo("kasun@example.lk");
        assertThat(response.user().roles()).containsExactlyInAnyOrder(Role.VAN_OWNER, Role.DRIVER);
    }

    @Test
    void registerRejectsDuplicateEmail() {
        RegisterRequest req = new RegisterRequest(
                "Kasun", "Perera", "kasun@example.lk", "+94771234567", "SecurePass123",
                Set.of(Role.PASSENGER)
        );
        when(userRepository.existsByEmail("kasun@example.lk")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(req))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void loginRejectsWrongPassword() {
        User user = createActiveUser(1L, "parent@example.lk", "RightPassword1", Role.PASSENGER);
        when(userRepository.findByEmail("parent@example.lk")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("parent@example.lk", "WrongPassword")))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void loginRejectsSuspendedAccount() {
        User user = createActiveUser(1L, "suspended@example.lk", "RightPassword1", Role.PASSENGER);
        user.setAccountStatus(AccountStatus.SUSPENDED);
        when(userRepository.findByEmail("suspended@example.lk")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("suspended@example.lk", "RightPassword1")))
                .isInstanceOf(UnauthorizedException.class);
    }

    private User createActiveUser(Long id, String email, String rawPassword, Role role) {
        User u = new User();
        u.setUserId(id);
        u.setFirstName("Test");
        u.setLastName("User");
        u.setEmail(email);
        u.setPhoneNumber("+94770000000");
        u.setPasswordHash(passwordEncoder.encode(rawPassword));
        u.setAccountStatus(AccountStatus.ACTIVE);
        UserRole ur = new UserRole();
        ur.setId(new UserRoleId(id, role));
        ur.setUser(u);
        u.getRoles().add(ur);
        return u;
    }
}
