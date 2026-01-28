package com.project.emailcampaign.service;

import com.project.emailcampaign.dto.request.CreateUserRequest;
import com.project.emailcampaign.dto.request.LoginRequest;
import com.project.emailcampaign.dto.response.AuthResponse;

public interface AuthService {

    AuthResponse login(LoginRequest request, String ipAddress);

    AuthResponse register(CreateUserRequest request);

    AuthResponse refreshToken(String refreshToken);

    void logout(String token, String refreshToken);
}
