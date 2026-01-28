package com.project.emailcampaign.service.impl;

import com.project.emailcampaign.dto.mapper.UserMapper;
import com.project.emailcampaign.dto.request.CreateUserRequest;
import com.project.emailcampaign.dto.request.LoginRequest;
import com.project.emailcampaign.dto.response.AuthResponse;
import com.project.emailcampaign.entity.User;
import com.project.emailcampaign.enums.UserRole;
import com.project.emailcampaign.exception.BadRequestException;
import com.project.emailcampaign.exception.DuplicateResourceException;
import com.project.emailcampaign.exception.ResourceNotFoundException;
import com.project.emailcampaign.repository.UserRepository;
import com.project.emailcampaign.security.CustomUserDetails;
import com.project.emailcampaign.security.JwtService;
import com.project.emailcampaign.service.AuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Value("${app.jwt.expiration}")
    private long jwtExpiration;

    @Override
    @Transactional
    public AuthResponse login(LoginRequest request, String ipAddress) {
        log.info("Login attempt for email: {}", request.getEmail());

        // Find user by email
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

        // Check if user is active
        if (!user.getIsActive()) {
            throw new BadRequestException("Account is deactivated");
        }

        // Verify password
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new BadCredentialsException("Invalid email or password");
        }

        // Update last login info
        user.updateLastLogin(ipAddress);
        userRepository.save(user);

        // Generate tokens
        CustomUserDetails userDetails = new CustomUserDetails(user);
        String accessToken = jwtService.generateToken(userDetails);
        String refreshToken = jwtService.generateRefreshToken(userDetails);

        log.info("User logged in successfully: {}", request.getEmail());

        return buildAuthResponse(user, accessToken, refreshToken);
    }

    @Override
    @Transactional
    public AuthResponse register(CreateUserRequest request) {
        log.info("Registration attempt for email: {}", request.getEmail());

        // Check if email already exists
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new DuplicateResourceException("Email already registered: " + request.getEmail());
        }

        // Create user entity
        User user = userMapper.toEntity(request);
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));

        // Save user
        User savedUser = userRepository.save(user);

        // Generate tokens
        CustomUserDetails userDetails = new CustomUserDetails(savedUser);
        String accessToken = jwtService.generateToken(userDetails);
        String refreshToken = jwtService.generateRefreshToken(userDetails);

        log.info("User registered successfully: {}", request.getEmail());

        return buildAuthResponse(savedUser, accessToken, refreshToken);
    }

    @Override
    @Transactional(readOnly = true)
    public AuthResponse refreshToken(String refreshToken) {
        log.debug("Refreshing token");

        try {
            String email = jwtService.extractUsername(refreshToken);

            User user = userRepository.findByEmail(email)
                    .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));

            if (!user.getIsActive()) {
                throw new BadRequestException("Account is deactivated");
            }

            CustomUserDetails userDetails = new CustomUserDetails(user);

            if (!jwtService.isTokenValid(refreshToken, userDetails)) {
                throw new BadRequestException("Invalid refresh token");
            }

            String newAccessToken = jwtService.generateToken(userDetails);
            String newRefreshToken = jwtService.generateRefreshToken(userDetails);

            return buildAuthResponse(user, newAccessToken, newRefreshToken);
        } catch (Exception e) {
            log.error("Error refreshing token: {}", e.getMessage());
            throw new BadRequestException("Invalid or expired refresh token");
        }
    }

    private AuthResponse buildAuthResponse(User user, String accessToken, String refreshToken) {
        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .tokenType("Bearer")
                .expiresIn(jwtExpiration / 1000) // Convert to seconds
                .user(AuthResponse.UserInfo.builder()
                        .id(user.getId())
                        .email(user.getEmail())
                        .fullName(user.getFullName())
                        .role(user.getRole())
                        .build())
                .build();
    }

    @Override
    public void logout(String token, String refreshToken) {
        // In a stateless JWT setup, logout can be handled on the client side by simply
        // deleting the tokens. If token blacklisting is required, implement it here.
        // TODO: Implement token blacklisting with Redis or database if needed.
        SecurityContextHolder.clearContext();
        log.info("Logout requested. Token invalidation not implemented in stateless JWT setup.");
    }
}
