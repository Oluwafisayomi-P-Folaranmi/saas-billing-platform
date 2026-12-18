package com.saas.user.mapper;

import com.saas.user.dto.response.TenantResponse;
import com.saas.user.entity.Tenant;

public class TenantMapper {

    private TenantMapper() {
    }

    public static TenantResponse toResponse(Tenant tenant) {

        return TenantResponse.builder()
                .id(tenant.getId())
                .name(tenant.getName())
                .domain(tenant.getDomain())
                .status(tenant.getStatus().name())
                .build();
    }
}