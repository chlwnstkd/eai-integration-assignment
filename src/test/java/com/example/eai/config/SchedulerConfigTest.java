package com.example.eai.config;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SchedulerConfigTest {

    @Test
    void loadDefaultConfiguration() {

        SchedulerConfig config =
                SchedulerConfig.load(key -> null);

        assertEquals(8080, config.apiPort());

        assertFalse(config.receiptEnabled());
        assertEquals(30, config.receiptDelaySeconds());
        assertEquals(10, config.receiptBatchSize());

        assertFalse(config.shipmentEnabled());
        assertEquals(30, config.shipmentDelaySeconds());
        assertEquals(20, config.shipmentBatchSize());

        assertFalse(config.ftpNoOverwriteConfirmed());
        assertFalse(config.canStartReceiptScheduler());
    }

    @Test
    void loadCustomConfiguration() {

        Map<String, String> environment = Map.of(
                "EAI_API_PORT", "9090",
                "EAI_RECEIPT_ENABLED", "true",
                "EAI_RECEIPT_DELAY", "120",
                "EAI_RECEIPT_BATCH_SIZE", "5",
                "EAI_SHIPMENT_ENABLED", "true",
                "EAI_SHIPMENT_DELAY", "60",
                "EAI_SHIPMENT_BATCH_SIZE", "10",
                "EAI_FTP_NO_OVERWRITE_CONFIRMED", "true"
        );

        SchedulerConfig config =
                SchedulerConfig.load(environment::get);

        assertEquals(9090, config.apiPort());

        assertTrue(config.receiptEnabled());
        assertEquals(120, config.receiptDelaySeconds());
        assertEquals(5, config.receiptBatchSize());

        assertTrue(config.shipmentEnabled());
        assertEquals(60, config.shipmentDelaySeconds());
        assertEquals(10, config.shipmentBatchSize());

        assertTrue(config.ftpNoOverwriteConfirmed());
        assertTrue(config.canStartReceiptScheduler());
    }

    @Test
    void rejectInvalidApiPort() {

        for (String value : new String[]{"0", "65536"}) {

            Map<String, String> environment =
                    Map.of("EAI_API_PORT", value);

            assertThrows(
                    IllegalArgumentException.class,
                    () -> SchedulerConfig.load(environment::get)
            );
        }
    }

    @Test
    void rejectInvalidSchedulerDelay() {

        for (String key : new String[]{
                "EAI_RECEIPT_DELAY",
                "EAI_SHIPMENT_DELAY"
        }) {

            for (String value : new String[]{"0", "-1", "86401"}) {

                Map<String, String> environment =
                        Map.of(key, value);

                assertThrows(
                        IllegalArgumentException.class,
                        () -> SchedulerConfig.load(environment::get)
                );
            }
        }
    }

    @Test
    void rejectInvalidBatchSize() {

        for (String key : new String[]{
                "EAI_RECEIPT_BATCH_SIZE",
                "EAI_SHIPMENT_BATCH_SIZE"
        }) {

            for (String value : new String[]{"0", "-1", "1000"}) {

                Map<String, String> environment =
                        Map.of(key, value);

                assertThrows(
                        IllegalArgumentException.class,
                        () -> SchedulerConfig.load(environment::get)
                );
            }
        }
    }

    @Test
    void rejectNonNumericConfiguration() {

        Map<String, String> environment = Map.of(
                "EAI_RECEIPT_BATCH_SIZE", "abc"
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> SchedulerConfig.load(environment::get)
        );
    }

    @Test
    void rejectInvalidBooleanConfiguration() {

        Map<String, String> environment = Map.of(
                "EAI_RECEIPT_ENABLED", "yes"
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> SchedulerConfig.load(environment::get)
        );
    }

    @Test
    void preventReceiptExecutionWithoutPolicyConfirmation() {

        Map<String, String> environment = Map.of(
                "EAI_RECEIPT_ENABLED", "true",
                "EAI_FTP_NO_OVERWRITE_CONFIRMED", "false"
        );

        SchedulerConfig config =
                SchedulerConfig.load(environment::get);

        assertTrue(config.receiptEnabled());
        assertFalse(config.ftpNoOverwriteConfirmed());
        assertFalse(config.canStartReceiptScheduler());
    }

    @Test
    void preventReceiptExecutionWhenSchedulerDisabled() {

        Map<String, String> environment = Map.of(
                "EAI_RECEIPT_ENABLED", "false",
                "EAI_FTP_NO_OVERWRITE_CONFIRMED", "true"
        );

        SchedulerConfig config =
                SchedulerConfig.load(environment::get);

        assertFalse(config.receiptEnabled());
        assertTrue(config.ftpNoOverwriteConfirmed());
        assertFalse(config.canStartReceiptScheduler());
    }
}