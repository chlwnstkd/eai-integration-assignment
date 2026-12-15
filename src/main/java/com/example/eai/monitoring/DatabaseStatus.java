package com.example.eai.monitoring;

import java.util.Map;

public record DatabaseStatus(
        boolean available,
        Long totalCount,
        Map<String, Long> statusCounts,
        String errorCode
) {

    public DatabaseStatus {

        statusCounts =
                Map.copyOf(statusCounts);
    }

    public static DatabaseStatus available(
            long totalCount,
            Map<String, Long> statusCounts
    ) {

        return new DatabaseStatus(
                true,
                totalCount,
                statusCounts,
                null
        );
    }

    public static DatabaseStatus unavailable() {

        return new DatabaseStatus(
                false,
                null,
                Map.of(),
                "DATABASE_QUERY_FAILED"
        );
    }
}