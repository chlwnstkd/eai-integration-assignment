
package com.example.eai;

import com.example.eai.config.AppConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Main {

    private static final Logger log =
            LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) {

        log.info("EAI application started.");

        AppConfig.getApplicantName();
        AppConfig.getApplicantPhone();
        AppConfig.getApplicantEmail();
        AppConfig.getApiUsername();
        AppConfig.getApiPassword();

        log.info("Required environment variables validated.");
        log.info("Application configuration is ready.");
    }
}
