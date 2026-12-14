package com.example.eai.model;

public record ConnectionInfo(

        String applicantKey,

        DatabaseConnectionInfo orderDatabase,

        DatabaseConnectionInfo shipmentDatabase,

        FtpConnectionInfo ftp

) {

    @Override
    public String toString() {
        return "ConnectionInfo[REDACTED]";
    }
}
