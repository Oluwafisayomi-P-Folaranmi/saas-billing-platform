package com.saas.subscription;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling   // powers the recurring-billing sweep (RenewalScheduler)
public class SubscriptionServiceApplication {

    public static void main(String[] args) {

        SpringApplication.run(SubscriptionServiceApplication.class, args);
    }
}
