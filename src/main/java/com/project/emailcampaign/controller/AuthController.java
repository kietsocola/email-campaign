package com.project.emailcampaign.controller;

import com.project.emailcampaign.dto.request.CreateUserRequest;
import com.project.emailcampaign.dto.response.ApiResponse;
import com.project.emailcampaign.dto.response.UserResponse;
import com.project.emailcampaign.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {
    
    private final UserService userService;
    
    @PostMapping("/register")
    public ResponseEntity<ApiResponse<UserResponse>> register(
            @Valid @RequestBody CreateUserRequest request) {
        log.info("Register request received for email: {}", request.getEmail());
        
        UserResponse user = userService.createUser(request);
        
        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(ApiResponse.success("User registered successfully", user));
    }
    
    // TODO: Add login endpoint with JWT token generation
    // TODO: Add logout endpoint
    // TODO: Add refresh token endpoint
}
