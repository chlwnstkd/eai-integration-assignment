package com.example.eai.scheduler;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class JobSchedulerTest {

    @Test
    void rejectInvalidJobName() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new JobScheduler(
                        "",
                        () -> {},
                        0,
                        1
                )
        );
    }

    @Test
    void rejectNullTask() {

        assertThrows(
                NullPointerException.class,
                () -> new JobScheduler(
                        "test",
                        null,
                        0,
                        1
                )
        );
    }

    @Test
    void rejectNegativeInitialDelay() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new JobScheduler(
                        "test",
                        () -> {},
                        -1,
                        1
                )
        );
    }

    @Test
    void rejectZeroDelay() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new JobScheduler(
                        "test",
                        () -> {},
                        0,
                        0
                )
        );
    }

    @Test
    void executeTaskRepeatedly()
            throws InterruptedException {

        CountDownLatch latch =
                new CountDownLatch(2);

        try (JobScheduler scheduler =
                     new JobScheduler(
                             "repeat-test",
                             latch::countDown,
                             0,
                             1
                     )) {

            scheduler.start();

            assertTrue(
                    latch.await(
                            5,
                            TimeUnit.SECONDS
                    )
            );

            assertTrue(scheduler.isRunning());
        }
    }

    @Test
    void continueAfterTaskException()
            throws InterruptedException {

        AtomicInteger executionCount =
                new AtomicInteger();

        CountDownLatch latch =
                new CountDownLatch(1);

        Runnable task = () -> {

            int count =
                    executionCount.incrementAndGet();

            if (count == 1) {

                throw new IllegalStateException(
                        "Simulated task failure."
                );
            }

            latch.countDown();
        };

        try (JobScheduler scheduler =
                     new JobScheduler(
                             "failure-test",
                             task,
                             0,
                             1
                     )) {

            scheduler.start();

            assertTrue(
                    latch.await(
                            5,
                            TimeUnit.SECONDS
                    )
            );

            assertTrue(
                    executionCount.get() >= 2
            );
        }
    }

    @Test
    void preventDuplicateStart()
            throws InterruptedException {

        AtomicInteger executionCount =
                new AtomicInteger();

        CountDownLatch firstExecution =
                new CountDownLatch(1);

        Runnable task = () -> {

            executionCount.incrementAndGet();

            firstExecution.countDown();
        };

        try (JobScheduler scheduler =
                     new JobScheduler(
                             "duplicate-test",
                             task,
                             0,
                             60
                     )) {

            scheduler.start();
            scheduler.start();

            assertTrue(
                    firstExecution.await(
                            5,
                            TimeUnit.SECONDS
                    )
            );

            scheduler.close();

            assertEquals(
                    1,
                    executionCount.get()
            );
        }
    }

    @Test
    void closeSchedulerSafely() {

        try (JobScheduler scheduler =
                     new JobScheduler(
                             "close-test",
                             () -> {},
                             60,
                             1
                     )) {

            scheduler.start();

            assertTrue(scheduler.isRunning());

            scheduler.close();

            assertFalse(scheduler.isRunning());
        }
    }

    @Test
    void preventRestartAfterClose() {

        try (JobScheduler scheduler =
                     new JobScheduler(
                             "restart-test",
                             () -> {},
                             0,
                             1
                     )) {

            scheduler.close();

            assertThrows(
                    IllegalStateException.class,
                    scheduler::start
            );
        }
    }

    @Test
    void allowRepeatedClose() {

        try (JobScheduler scheduler =
                     new JobScheduler(
                             "repeated-close-test",
                             () -> {},
                             0,
                             1
                     )) {

            scheduler.close();

            assertDoesNotThrow(
                    scheduler::close
            );
        }
    }
}