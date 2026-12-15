package com.example.eai.config;

import java.util.Objects;
import java.util.function.Function;

public record SchedulerConfig(
        int apiPort,
        boolean receiptEnabled,
        int receiptDelaySeconds,
        int receiptBatchSize,
        boolean shipmentEnabled,
        int shipmentDelaySeconds,
        int shipmentBatchSize,
        boolean ftpNoOverwriteConfirmed
) {

    public SchedulerConfig {

        validateRange(apiPort, 1, 65535, "API port");

        validateRange(
                receiptDelaySeconds,
                1,
                86400,
                "Receipt delay"
        );

        validateRange(
                shipmentDelaySeconds,
                1,
                86400,
                "Shipment delay"
        );

        validateRange(
                receiptBatchSize,
                1,
                999,
                "Receipt batch size"
        );

        validateRange(
                shipmentBatchSize,
                1,
                999,
                "Shipment batch size"
        );
    }

    public static SchedulerConfig load() {

        return load(System::getenv);
    }

    public static SchedulerConfig load(
            Function<String, String> env
    ) {

        Objects.requireNonNull(env);

        return new SchedulerConfig(
                readInt(env, "EAI_API_PORT", 8080),

                readBoolean(
                        env,
                        "EAI_RECEIPT_ENABLED",
                        false
                ),

                readInt(
                        env,
                        "EAI_RECEIPT_DELAY",
                        30
                ),

                readInt(
                        env,
                        "EAI_RECEIPT_BATCH_SIZE",
                        10
                ),

                readBoolean(
                        env,
                        "EAI_SHIPMENT_ENABLED",
                        false
                ),

                readInt(
                        env,
                        "EAI_SHIPMENT_DELAY",
                        30
                ),

                readInt(
                        env,
                        "EAI_SHIPMENT_BATCH_SIZE",
                        20
                ),

                readBoolean(
                        env,
                        "EAI_FTP_NO_OVERWRITE_CONFIRMED",
                        false
                )
        );
    }

    public boolean canStartReceiptScheduler() {

        return receiptEnabled
                && ftpNoOverwriteConfirmed;
    }

    private static int readInt(
            Function<String, String> env,
            String key,
            int defaultValue
    ) {

        String value = env.apply(key);

        if (value == null) {
            return defaultValue;
        }

        try {

            return Integer.parseInt(value.strip());

        } catch (NumberFormatException e) {

            throw new IllegalArgumentException(
                    "Invalid integer configuration: " + key
            );
        }
    }

    private static boolean readBoolean(
            Function<String, String> env,
            String key,
            boolean defaultValue
    ) {

        String value = env.apply(key);

        if (value == null) {
            return defaultValue;
        }

        if ("true".equalsIgnoreCase(value)) {
            return true;
        }

        if ("false".equalsIgnoreCase(value)) {
            return false;
        }

        throw new IllegalArgumentException(
                "Invalid boolean configuration: " + key
        );
    }

    private static void validateRange(
            int value,
            int min,
            int max,
            String fieldName
    ) {

        if (value < min || value > max) {

            throw new IllegalArgumentException(
                    "Invalid configuration range: "
                            + fieldName
            );
        }
    }
}