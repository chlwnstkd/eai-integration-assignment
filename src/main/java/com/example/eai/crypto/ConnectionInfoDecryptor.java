
package com.example.eai.crypto;

import com.example.eai.model.ConnectionInfo;
import com.example.eai.model.DatabaseConnectionInfo;
import com.example.eai.model.FtpConnectionInfo;
import com.example.eai.model.RecruitmentResponse;
import com.fasterxml.jackson.databind.JsonNode;

import java.security.GeneralSecurityException;

public class ConnectionInfoDecryptor {

    private final AesDecryptor aesDecryptor;

    public ConnectionInfoDecryptor(
            AesDecryptor aesDecryptor
    ) {
        this.aesDecryptor = aesDecryptor;
    }

    public ConnectionInfo decrypt(
            RecruitmentResponse response
    ) throws GeneralSecurityException {

        DatabaseConnectionInfo orderDatabase =
                decryptDatabase(
                        response.orderConnection(),
                        "ORDER_TB_CONN"
                );

        DatabaseConnectionInfo shipmentDatabase =
                decryptDatabase(
                        response.shipmentConnection(),
                        "SHIPMENT_TB_CONN"
                );

        FtpConnectionInfo ftp =
                decryptFtp(response.ftpConnection());

        return new ConnectionInfo(
                response.applicantKey(),
                orderDatabase,
                shipmentDatabase,
                ftp
        );
    }

    private DatabaseConnectionInfo decryptDatabase(
            JsonNode node,
            String group
    ) throws GeneralSecurityException {

        return new DatabaseConnectionInfo(
                decryptField(node, group, "URL"),
                decryptField(node, group, "ID"),
                decryptField(node, group, "PASSWORD"),
                decryptField(node, group, "TABLE")
        );
    }

    private FtpConnectionInfo decryptFtp(
            JsonNode node
    ) throws GeneralSecurityException {

        String group = "FTP_CONN";

        String portText =
                decryptField(node, group, "PORT");

        int port = Integer.parseInt(portText);

        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException(
                    "Invalid FTP port."
            );
        }

        return new FtpConnectionInfo(
                decryptField(node, group, "URL"),
                port,
                decryptField(node, group, "ID"),
                decryptField(node, group, "PASSWORD"),
                decryptField(node, group, "PATH")
        );
    }

    private String decryptField(
            JsonNode node,
            String group,
            String fieldName
    ) throws GeneralSecurityException {

        String fieldPath = group + "." + fieldName;

        JsonNode field = node.path(fieldName);

        if (!field.isTextual()
                || field.asText().isBlank()) {

            throw new IllegalArgumentException(
                    "Missing encrypted field: " + fieldPath
            );
        }

        try {

            String decrypted =
                    aesDecryptor.decrypt(field.asText());

            if (decrypted.isBlank()) {
                throw new IllegalArgumentException(
                        "Empty decrypted value."
                );
            }

            return decrypted;

        } catch (IllegalArgumentException |
                 GeneralSecurityException e) {

            throw new GeneralSecurityException(
                    "Failed to decrypt field: " + fieldPath
            );
        }
    }
}
