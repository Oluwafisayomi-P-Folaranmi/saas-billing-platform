package com.saas.user.controller;

import com.saas.user.api.ApiResponse;
import com.saas.user.dto.request.CreateUserRequest;
import com.saas.user.dto.response.UserResponse;
import com.saas.user.entity.User;
import com.saas.user.mapper.UserMapper;
import com.saas.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @PostMapping("/admin")
    public ApiResponse<UserResponse> createAdminUser(@Valid @RequestBody CreateUserRequest request) {

        User user = userService.createAdminUser(
                request.getTenantId(),
                request.getEmail(),
                request.getPassword()
        );

        UserResponse response = UserMapper.toResponse(user);

        return ApiResponse.<UserResponse>builder()
                .success(true)
                .message("Admin user created successfully")
                .data(response)
                .build();
    }
}