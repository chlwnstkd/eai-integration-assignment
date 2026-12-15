package com.example.eai.api;

import com.example.eai.service.OrderService;
import com.example.eai.repository.OrderRepository;
import com.sun.net.httpserver.HttpServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class OrderApiServer implements AutoCloseable {

    private static final Logger log =
            LoggerFactory.getLogger(OrderApiServer.class);

    private final HttpServer server;

    private final ExecutorService executor;

    public OrderApiServer(
            int port,
            OrderService orderService
    ) throws IOException {

        this(port, orderService, null);
    }

    public OrderApiServer(
            int port,
            OrderService orderService,
            OrderRepository orderRepository
    ) throws IOException {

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
                        orderRepository
                )
        );

        executor = Executors.newFixedThreadPool(4);

        server.setExecutor(executor);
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