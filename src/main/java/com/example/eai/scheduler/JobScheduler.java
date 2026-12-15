package com.example.eai.scheduler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class JobScheduler implements AutoCloseable {

    private static final Logger log =
            LoggerFactory.getLogger(JobScheduler.class);

    private final String jobName;

    private final Runnable task;

    private final long initialDelaySeconds;

    private final long delaySeconds;

    private final ScheduledExecutorService executor;

    private boolean started = false;

    private boolean closed = false;

    public JobScheduler(
            String jobName,
            Runnable task,
            long initialDelaySeconds,
            long delaySeconds
    ) {

        if (jobName == null || jobName.isBlank()) {

            throw new IllegalArgumentException(
                    "Job name is required."
            );
        }

        if (initialDelaySeconds < 0
                || delaySeconds < 1) {

            throw new IllegalArgumentException(
                    "Invalid scheduler delay."
            );
        }

        this.jobName = jobName;

        this.task = Objects.requireNonNull(task);

        this.initialDelaySeconds =
                initialDelaySeconds;

        this.delaySeconds = delaySeconds;

        this.executor =
                Executors.newSingleThreadScheduledExecutor(
                        runnable -> {

                            Thread thread = new Thread(
                                    runnable,
                                    jobName + "-scheduler"
                            );

                            thread.setDaemon(false);

                            return thread;
                        }
                );
    }

    public synchronized void start() {

        if (closed) {

            throw new IllegalStateException(
                    "Scheduler is already closed."
            );
        }

        if (started) {

            log.warn(
                    "Scheduler already started. Job: {}",
                    jobName
            );

            return;
        }

        executor.scheduleWithFixedDelay(
                this::executeSafely,
                initialDelaySeconds,
                delaySeconds,
                TimeUnit.SECONDS
        );

        started = true;

        log.info(
                "Scheduler started. Job: {}, InitialDelay: {}s, Delay: {}s",
                jobName,
                initialDelaySeconds,
                delaySeconds
        );
    }

    private void executeSafely() {

        long startTime = System.nanoTime();

        log.info(
                "Scheduled job started. Job: {}",
                jobName
        );

        try {

            task.run();

            log.info(
                    "Scheduled job execution returned. Job: {}",
                    jobName
            );

        } catch (RuntimeException e) {

            log.error(
                    "Scheduled job failed. Job: {}, Type: {}",
                    jobName,
                    e.getClass().getSimpleName()
            );

        } finally {

            long elapsedMillis =
                    TimeUnit.NANOSECONDS.toMillis(
                            System.nanoTime() - startTime
                    );

            log.info(
                    "Scheduled job finished. Job: {}, Duration: {}ms",
                    jobName,
                    elapsedMillis
            );
        }
    }

    public synchronized boolean isRunning() {

        return started
                && !closed
                && !executor.isShutdown();
    }

    @Override
    public void close() {

        synchronized (this) {

            if (closed) {
                return;
            }

            closed = true;

            executor.shutdown();
        }

        try {

            if (!executor.awaitTermination(
                    5,
                    TimeUnit.SECONDS
            )) {

                executor.shutdownNow();

                if (!executor.awaitTermination(
                        5,
                        TimeUnit.SECONDS
                )) {

                    log.warn(
                            "Scheduler termination not confirmed. Job: {}",
                            jobName
                    );
                }
            }

        } catch (InterruptedException e) {

            executor.shutdownNow();

            Thread.currentThread().interrupt();

        } finally {

            log.info(
                    "Scheduler shutdown requested. Job: {}, Terminated: {}",
                    jobName,
                    executor.isTerminated()
            );
        }
    }
}