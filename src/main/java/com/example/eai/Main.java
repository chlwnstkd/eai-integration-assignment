package com.example.eai;

import com.example.eai.bootstrap.ApplicationContext;
import com.example.eai.bootstrap.ApplicationInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.security.GeneralSecurityException;

public class Main {

    private static final Logger log =
            LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) {

        log.info("EAI application started.");

        try {

            // 1. 애플리케이션 초기화
            ApplicationInitializer initializer =
                    new ApplicationInitializer();

            ApplicationContext context =
                    initializer.initialize();

            // 2. 초기화 결과 확인
            log.info("Order database configuration ready.");
            log.info("Shipment database configuration ready.");
            log.info("FTP configuration ready.");

            log.info("Normalized sample XML length: {}",
                    context.sampleXml().length());

            log.info("EAI application initialization successful.");

            // TODO: Oracle JDBC connection
            // TODO: Order XML parsing
            // TODO: REST API server
            // TODO: Receipt FTP upload
            // TODO: Shipment scheduler

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            log.error("Application initialization interrupted.");

            System.exit(1);

        } catch (GeneralSecurityException e) {

            log.error("Connection info decryption failed.");

            System.exit(1);

        } catch (CharacterCodingException e) {

            log.error("Sample data character decoding failed.");

            System.exit(1);

        } catch (ParserConfigurationException e) {

            log.error("XML parser configuration failed.");

            System.exit(1);

        } catch (SAXParseException e) {

            log.error(
                    "XML parsing failed. Line: {}, Column: {}",
                    e.getLineNumber(),
                    e.getColumnNumber()
            );

            System.exit(1);

        } catch (SAXException e) {

            log.error("XML processing failed.");

            System.exit(1);

        } catch (IOException e) {

            log.error(
                    "Initialization I/O failed. Type: {}",
                    e.getClass().getSimpleName()
            );

            System.exit(1);

        } catch (IllegalArgumentException |
                 IllegalStateException e) {

            log.error("Invalid initialization data or configuration.");

            System.exit(1);
        }
    }
}