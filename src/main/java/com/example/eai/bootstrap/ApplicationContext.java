package com.example.eai.bootstrap;

import com.example.eai.model.ConnectionInfo;

public record ApplicationContext(

        ConnectionInfo connectionInfo,

        String sampleXml

) {

    public ApplicationContext {

        if (connectionInfo == null) {
            throw new IllegalArgumentException(
                    "Connection info is required."
            );
        }

        if (sampleXml == null || sampleXml.isBlank()) {
            throw new IllegalArgumentException(
                    "Sample XML is required."
            );
        }
    }

    @Override
    public String toString() {
        return "ApplicationContext[REDACTED]";
    }
}