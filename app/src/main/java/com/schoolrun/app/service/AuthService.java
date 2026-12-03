package com.schoolrun.app.service;

import com.schoolrun.app.dto.AuthDtos.*;
import com.schoolrun.app.enums.AccountStatus;
import com.schoolrun.app.enums.Role;
import com.schoolrun.app.exception.ConflictException;
import com.schoolrun.app.exception.ResourceNotFoundException;
import com.schoolrun.app.exception.UnauthorizedException;
import com.schoolrun.app.model.User;
import com.schoolrun.app.model.UserRole;
import com.schoolrun.app.model.UserRoleId;
import com.schoolrun.app.repository.UserRepository;
import com.schoolrun.app.security.JwtService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists.");
        }

        User user = new User();
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setEmail(normalizedEmail);
        user.setPhoneNumber(request.phoneNumber().trim());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setAccountStatus(AccountStatus.ACTIVE);

        User saved = userRepository.save(user);

        for (Role role : request.roles()) {
            UserRole userRole = new UserRole();
            userRole.setId(new UserRoleId(saved.getUserId(), role));
            userRole.setUser(saved);
            saved.getRoles().add(userRole);
        }
        saved = userRepository.save(saved);

        log.info("AUDIT_AUTH user registered userId={} roles={}", saved.getUserId(), request.roles());
        return buildAuthResponse(saved);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password."));

        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new UnauthorizedException("Account is not active.");
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new UnauthorizedException("Invalid email or password.");
        }

        user.getRoles().size();
        log.info("AUDIT_AUTH user logged in userId={}", user.getUserId());
        return buildAuthResponse(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse refresh(RefreshTokenRequest request) {
        JwtService.TokenClaims claims = jwtService.parseAndValidate(request.refreshToken(), "refresh")
                .orElseThrow(() -> new UnauthorizedException("Invalid or expired refresh token."));

        User user = userRepository.findById(claims.userId())
                .orElseThrow(() -> new UnauthorizedException("User account no longer exists."));

        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new UnauthorizedException("Account is not active.");
        }

        user.getRoles().size();
        return buildAuthResponse(user);
    }

    public void logout(String accessToken, String refreshToken) {
        jwtService.revokeToken(accessToken);
        jwtService.revokeToken(refreshToken);
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getCurrentUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
        return toUserProfile(user);
    }

    @Transactional
    public UserProfileResponse updateCurrentUser(Long userId, UpdateUserProfileRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        if (request.firstName() != null && !request.firstName().isBlank()) {
            user.setFirstName(request.firstName().trim());
        }
        if (request.lastName() != null && !request.lastName().isBlank()) {
            user.setLastName(request.lastName().trim());
        }
        if (request.phoneNumber() != null && !request.phoneNumber().isBlank()) {
            user.setPhoneNumber(request.phoneNumber().trim());
        }

        User saved = userRepository.save(user);
        return toUserProfile(saved);
    }

    private AuthResponse buildAuthResponse(User user) {
        Set<Role> roles = user.getRoles().stream()
                .map(UserRole::getRole)
                .collect(Collectors.toSet());
        String accessToken = jwtService.generateAccessToken(user.getUserId(), user.getEmail(), roles);
        String refreshToken = jwtService.generateRefreshToken(user.getUserId(), user.getEmail(), roles);
        return new AuthResponse(
                accessToken,
                refreshToken,
                "Bearer",
                jwtService.getAccessExpirationSeconds(),
                toUserProfile(user)
        );
    }

    public static UserProfileResponse toUserProfile(User user) {
        Set<Role> roles = user.getRoles().stream()
                .map(UserRole::getRole)
                .collect(Collectors.toSet());
        return new UserProfileResponse(
                user.getUserId(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail(),
                user.getPhoneNumber(),
                user.getAccountStatus(),
                roles,
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}
