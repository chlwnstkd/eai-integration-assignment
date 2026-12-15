package com.example.eai.monitoring;

import java.time.Instant;
import java.util.Objects;

public record IntegrationMetricsSnapshot(
        Instant startedAt,
        Instant collectedAt,
        long uptimeSeconds,
        MetricsSnapshot order,
        MetricsSnapshot receipt,
        MetricsSnapshot shipment
) {

    public IntegrationMetricsSnapshot {

        Objects.requireNonNull(startedAt);
        Objects.requireNonNull(collectedAt);
        Objects.requireNonNull(order);
        Objects.requireNonNull(receipt);
        Objects.requireNonNull(shipment);

        if (uptimeSeconds < 0) {

            throw new IllegalArgumentException(
                    "Uptime cannot be negative."
            );
        }
    }
}