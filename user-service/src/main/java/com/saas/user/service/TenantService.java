package com.saas.user.service;

import com.saas.user.entity.Tenant;
import com.saas.user.entity.TenantStatus;
import com.saas.user.exception.BadRequestException;
import com.saas.user.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TenantService {

    private final TenantRepository tenantRepository;

    public Tenant createTenant(String name, String domain) {

        if (tenantRepository.findByDomain(domain).isPresent()) {
            throw new BadRequestException("Domain already registered");
        }

        if (tenantRepository.findByName(name).isPresent()) {
            throw new BadRequestException("Tenant name already exists");
        }

        Tenant tenant = Tenant.builder()
                .name(name)
                .domain(domain)
                .status(TenantStatus.ACTIVE)
                .build();

        return tenantRepository.save(tenant);
    }
}