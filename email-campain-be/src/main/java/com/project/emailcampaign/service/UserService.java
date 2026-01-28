package com.project.emailcampaign.service;

import com.project.emailcampaign.dto.request.CreateUserRequest;
import com.project.emailcampaign.dto.request.UpdateUserRequest;
import com.project.emailcampaign.dto.response.PageResponse;
import com.project.emailcampaign.dto.response.UserResponse;
import org.springframework.data.domain.Pageable;

public interface UserService {
    
    UserResponse createUser(CreateUserRequest request);
    
    UserResponse getUserById(Long id);
    
    UserResponse getUserByEmail(String email);
    
    PageResponse<UserResponse> getAllUsers(Pageable pageable);
    
    UserResponse updateUser(Long id, UpdateUserRequest request);
    
    void deleteUser(Long id);
    
    Boolean existsByEmail(String email);
}