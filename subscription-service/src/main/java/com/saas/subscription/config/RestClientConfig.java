package com.saas.subscription.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class RestClientConfig {

    @Bean
    public RestClient billingRestClient(@Value("${billing.service.url}") String billingUrl) {
        return RestClient.builder()
                .baseUrl(billingUrl)
                .build();
    }
}
