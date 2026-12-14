package com.example.eai.model;

public record FtpConnectionInfo(

        String url,
        int port,
        String id,
        String password,
        String path

) {

    @Override
    public String toString() {
        return "FtpConnectionInfo[REDACTED]";
    }
}
