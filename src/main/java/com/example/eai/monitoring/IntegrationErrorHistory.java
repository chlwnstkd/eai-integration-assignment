package com.example.eai.monitoring;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Objects;

public class IntegrationErrorHistory {

    private final int capacity;

    private final Deque<IntegrationError> errors =
            new ArrayDeque<>();

    public IntegrationErrorHistory() {

        this(200);
    }

    public IntegrationErrorHistory(int capacity) {

        if (capacity < 1) {

            throw new IllegalArgumentException(
                    "Positive error history capacity is required."
            );
        }

        this.capacity = capacity;
    }

    public synchronized void record(
            IntegrationError error
    ) {

        Objects.requireNonNull(error);

        while (errors.size() >= capacity) {

            errors.removeFirst();
        }

        errors.addLast(error);
    }

    public synchronized void record(
            String orderId,
            IntegrationType integrationType,
            String stage,
            String errorCode
    ) {

        record(
                IntegrationError.create(
                        orderId,
                        integrationType,
                        stage,
                        errorCode
                )
        );
    }

    public synchronized List<IntegrationError> findAll() {

        return List.copyOf(errors);
    }

    public synchronized List<IntegrationError>
    findByOrderId(String orderId) {

        Objects.requireNonNull(orderId);

        return errors.stream()
                .filter(error ->
                        orderId.equals(error.orderId())
                )
                .toList();
    }

    public synchronized int size() {

        return errors.size();
    }
}