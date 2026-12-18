package com.saas.subscription.scheduler;

import com.saas.subscription.service.SubscriptionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * The recurring-billing clock. On a fixed cadence it asks the service to re-bill
 * every subscription whose period has ended.
 *
 * fixedDelay (not fixedRate) so a slow sweep never overlaps the next one. The
 * interval is short in dev so renewals of a MINUTELY test plan are visible quickly;
 * in production this would be minutes/hours and the query would page.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RenewalScheduler {

    private final SubscriptionService subscriptionService;

    @Scheduled(fixedDelayString = "${billing.renewal.interval-ms:30000}")
    public void sweep() {
        subscriptionService.runDueRenewals();
    }
}
