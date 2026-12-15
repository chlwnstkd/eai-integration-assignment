package com.example.eai.util;

import java.util.Locale;

public class OrderIdGenerator {

    private static final int MAX_NUMBER = 999;

    public int extractNumber(String orderId) {

        if (orderId == null
                || !orderId.matches("O[0-9]{3}")) {

            throw new IllegalArgumentException(
                    "Invalid ORDER_ID format."
            );
        }

        return Integer.parseInt(
                orderId.substring(1)
        );
    }

    public String generate(int number) {

        if (number < 1 || number > MAX_NUMBER) {

            throw new IllegalStateException(
                    "ORDER_ID number range exceeded."
            );
        }

        return String.format(
                Locale.ROOT,
                "O%03d",
                number
        );
    }
}