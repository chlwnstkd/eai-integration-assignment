
package com.example.eai;

import com.example.eai.client.RecruitmentApiClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

public class Main {

    private static final Logger log =
            LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) {

        log.info("EAI application started.");

        try {

            RecruitmentApiClient apiClient =
                    new RecruitmentApiClient();

            String response =
                    apiClient.fetchConnectionInfo();

            log.info("API call completed successfully.");

            log.info("Response length: {} characters",
                    response.length());

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            log.error("API request was interrupted.");

            System.exit(1);

        } catch (IOException e) {

            log.error("API communication failed. Type: {}",
                    e.getClass().getSimpleName());

            System.exit(1);

        } catch (IllegalArgumentException |
                 IllegalStateException e) {

            log.error("Invalid or missing API configuration.");

            System.exit(1);
        }
    }
}
