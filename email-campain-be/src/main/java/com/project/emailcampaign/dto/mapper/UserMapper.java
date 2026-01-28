package com.project.emailcampaign.dto.mapper;

import com.project.emailcampaign.dto.request.CreateUserRequest;
import com.project.emailcampaign.dto.request.UpdateUserRequest;
import com.project.emailcampaign.dto.response.UserResponse;
import com.project.emailcampaign.entity.User;
import com.project.emailcampaign.enums.UserRole;

import org.springframework.stereotype.Component;

@Component
public class UserMapper {
    
    public User toEntity(CreateUserRequest request) {
        return User.builder()
            .email(request.getEmail())
            .fullName(request.getFullName())
            .role(UserRole.VIEWER)
            .build();
    }
    
    public UserResponse toResponse(User user) {
        return UserResponse.builder()
            .id(user.getId())
            .email(user.getEmail())
            .fullName(user.getFullName())
            .role(user.getRole())
            .isActive(user.getIsActive())
            .isEmailVerified(user.getIsEmailVerified())
            .emailVerifiedAt(user.getEmailVerifiedAt())
            .lastLoginAt(user.getLastLoginAt())
            .createdAt(user.getCreatedAt())
            .updatedAt(user.getUpdatedAt())
            .build();
    }
    
    public void updateEntity(User user, UpdateUserRequest request) {
        if (request.getFullName() != null) {
            user.setFullName(request.getFullName());
        }
        if (request.getRole() != null) {
            user.setRole(request.getRole());
        }
        if (request.getIsActive() != null) {
            user.setIsActive(request.getIsActive());
        }
    }
}