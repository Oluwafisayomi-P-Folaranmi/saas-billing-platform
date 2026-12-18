package com.saas.subscription.entity;

public enum SubscriptionStatus {
    PENDING,    // created, awaiting first successful payment
    ACTIVE,     // paid and within the current period → access granted
    PAST_DUE,   // renewal payment failed, in grace window
    CANCELLED,  // ended by the tenant or after grace exhausted
    EXPIRED     // period ended and not renewed
}
