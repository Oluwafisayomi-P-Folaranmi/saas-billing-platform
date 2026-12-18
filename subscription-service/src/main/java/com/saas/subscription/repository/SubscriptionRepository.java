package com.saas.subscription.repository;

import com.saas.subscription.entity.Subscription;
import com.saas.subscription.entity.SubscriptionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public interface SubscriptionRepository extends JpaRepository<Subscription, UUID> {

    List<Subscription> findByTenantId(UUID tenantId);

    // The renewal sweep: subscriptions due to be (re-)charged before the cutoff.
    // ACTIVE → a normal renewal; PAST_DUE → a dunning retry. (PENDING and terminal
    // states have a null nextBillingDate and are excluded.)
    List<Subscription> findByStatusInAndNextBillingDateLessThanEqual(
            Collection<SubscriptionStatus> statuses, LocalDateTime cutoff);
}
