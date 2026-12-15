package com.example.eai.api;

import com.example.eai.service.OrderService;
import com.example.eai.repository.OrderRepository;
import com.example.eai.repository.ReceiptHistoryRepository;
import com.example.eai.monitoring.IntegrationMetrics;
import com.example.eai.monitoring.IntegrationErrorHistory;
import com.example.eai.monitoring.MonitoringResponse;
import com.example.eai.monitoring.OrderDetailService;
import com.sun.net.httpserver.HttpServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

public class OrderApiServer implements AutoCloseable {

    private static final Logger log =
            LoggerFactory.getLogger(OrderApiServer.class);

    private final HttpServer server;

    private final ExecutorService executor;

    public OrderApiServer(
            int port,
            OrderService orderService
    ) throws IOException {

        this(
                port,
                orderService,
                null,
                new IntegrationMetrics(),
                null
        );
    }

    public OrderApiServer(
            int port,
            OrderService orderService,
            OrderRepository orderRepository
    ) throws IOException {

        this(
                port,
                orderService,
                orderRepository,
                new IntegrationMetrics(),
                null
        );
    }

    public OrderApiServer(
            int port,
            OrderService orderService,
            OrderRepository orderRepository,
            IntegrationMetrics metrics
    ) throws IOException {

        this(
                port,
                orderService,
                orderRepository,
                metrics,
                null
        );
    }

    public OrderApiServer(
            int port,
            OrderService orderService,
            OrderRepository orderRepository,
            IntegrationMetrics metrics,
            Supplier<MonitoringResponse> monitorSupplier
    ) throws IOException {

        Objects.requireNonNull(orderService);

        Objects.requireNonNull(metrics);

        server = HttpServer.create(
                new InetSocketAddress(
                        "127.0.0.1",
                        port
                ),
                50
        );

        server.createContext(
                "/api/orders",
                new OrderHandler(
                        orderService,
                        orderRepository,
                        metrics
                )
        );

        server.createContext(
                "/api/health",
                new HealthHandler()
        );

        if (monitorSupplier != null) {

            server.createContext(
                    "/api/monitoring",
                    new MonitoringHandler(
                            monitorSupplier
                    )
            );
        }

        executor =
                Executors.newFixedThreadPool(4);

        server.setExecutor(executor);
    }

    public void registerDetailMonitoring(
            OrderDetailService orderDetailService,
            IntegrationErrorHistory errorHistory,
            ReceiptHistoryRepository receiptHistoryRepository
    ) {

        Objects.requireNonNull(orderDetailService);

        Objects.requireNonNull(errorHistory);

        Objects.requireNonNull(receiptHistoryRepository);

        server.createContext(
                "/api/orders/",
                new OrderDetailHandler(
                        orderDetailService
                )
        );

        server.createContext(
                "/api/monitoring/errors",
                new ErrorHistoryHandler(
                        errorHistory,
                        receiptHistoryRepository
                )
        );
    }

    public void start() {

        server.start();

        log.info(
                "Order API server started: http://127.0.0.1:{}/api/orders",
                getPort()
        );
    }

    public int getPort() {

        return server.getAddress().getPort();
    }

    @Override
    public void close() {

        server.stop(1);

        executor.shutdown();

        log.info("Order API server stopped.");
    }
}