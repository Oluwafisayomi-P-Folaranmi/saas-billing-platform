package com.saas.user.dto.response;

import lombok.Builder;
import lombok.Data;

import java.util.UUID;

@Data
@Builder
public class TenantResponse {

    private UUID id;
    private String name;
    private String domain;
    private String status;
}