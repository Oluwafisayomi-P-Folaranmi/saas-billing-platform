package com.saas.user.controller;

import com.saas.user.api.ApiResponse;
import com.saas.user.dto.request.CreateTenantRequest;
import com.saas.user.dto.response.TenantResponse;
import com.saas.user.entity.Tenant;
import com.saas.user.mapper.TenantMapper;
import com.saas.user.service.TenantService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/tenants")
@RequiredArgsConstructor
public class TenantController {

    private final TenantService tenantService;

    @PostMapping
    public ApiResponse<TenantResponse> createTenant(@Valid @RequestBody CreateTenantRequest request) {

        Tenant tenant = tenantService.createTenant(
                request.getName(),
                request.getDomain()
        );

        TenantResponse response = TenantMapper.toResponse(tenant);

        return ApiResponse.<TenantResponse>builder()
                .success(true)
                .message("Tenant created successfully")
                .data(response)
                .build();
    }
}