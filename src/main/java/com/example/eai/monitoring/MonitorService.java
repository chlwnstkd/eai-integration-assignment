package com.example.eai.monitoring;

import com.example.eai.database.DatabaseConnectionChecker;
import com.example.eai.model.ConnectionInfo;
import com.example.eai.repository.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.SQLException;
import java.util.Map;
import java.util.Objects;
import java.util.function.BooleanSupplier;

public class MonitorService {

    private static final Logger log =
            LoggerFactory.getLogger(
                    MonitorService.class
            );

    private final OrderRepository orderRepository;

    private final ConnectionInfo connectionInfo;

    private final IntegrationMetrics metrics;

    private final BooleanSupplier receiptRunning;

    private final BooleanSupplier shipmentRunning;

    public MonitorService(
            OrderRepository orderRepository,
            ConnectionInfo connectionInfo,
            IntegrationMetrics metrics,
            BooleanSupplier receiptRunning,
            BooleanSupplier shipmentRunning
    ) {

        this.orderRepository =
                Objects.requireNonNull(orderRepository);

        this.connectionInfo =
                Objects.requireNonNull(connectionInfo);

        this.metrics =
                Objects.requireNonNull(metrics);

        this.receiptRunning =
                Objects.requireNonNull(receiptRunning);

        this.shipmentRunning =
                Objects.requireNonNull(shipmentRunning);
    }

    public MonitoringResponse getMonitoringStatus() {

        DatabaseStatus orderDatabase =
                getOrderDatabaseStatus();

        DatabaseStatus shipmentDatabase =
                getShipmentDatabaseStatus();

        String applicationStatus =
                orderDatabase.available()
                        && shipmentDatabase.available()
                        ? "RUNNING"
                        : "DEGRADED";

        return new MonitoringResponse(
                applicationStatus,
                orderDatabase,
                shipmentDatabase,
                receiptRunning.getAsBoolean(),
                shipmentRunning.getAsBoolean(),
                metrics.snapshotAll()
        );
    }

    private DatabaseStatus getOrderDatabaseStatus() {

        try {

            Map<String, Long> statusCounts =
                    orderRepository.countByStatus();

            long totalCount =
                    statusCounts.values()
                            .stream()
                            .mapToLong(Long::longValue)
                            .sum();

            return DatabaseStatus.available(
                    totalCount,
                    statusCounts
            );

        } catch (SQLException | RuntimeException e) {

            log.warn(
                    "Order database monitoring failed. Type: {}",
                    e.getClass().getSimpleName()
            );

            return DatabaseStatus.unavailable();
        }
    }

    private DatabaseStatus
    getShipmentDatabaseStatus() {

        try {

            DatabaseConnectionChecker checker =
                    new DatabaseConnectionChecker();

            long totalCount =
                    checker.check(
                            connectionInfo.shipmentDatabase(),
                            connectionInfo.applicantKey()
                    );

            return DatabaseStatus.available(
                    totalCount,
                    Map.of()
            );

        } catch (SQLException | RuntimeException e) {

            log.warn(
                    "Shipment database monitoring failed. Type: {}",
                    e.getClass().getSimpleName()
            );

            return DatabaseStatus.unavailable();
        }
    }
}