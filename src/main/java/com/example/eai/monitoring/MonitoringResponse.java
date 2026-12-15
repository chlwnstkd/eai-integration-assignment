package com.example.eai.monitoring;

public record MonitoringResponse(
        String applicationStatus,
        DatabaseStatus orderDatabase,
        DatabaseStatus shipmentDatabase,
        boolean receiptSchedulerRunning,
        boolean shipmentSchedulerRunning,
        IntegrationMetricsSnapshot metrics
) {
}