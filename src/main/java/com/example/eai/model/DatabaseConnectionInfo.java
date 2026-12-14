package com.example.eai.model;

public record DatabaseConnectionInfo(

        String url,
        String id,
        String password,
        String table

) {

    @Override
    public String toString() {
        return "DatabaseConnectionInfo[REDACTED]";
    }
}
