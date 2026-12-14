package com.gym.model.dto;

public class DbStatusResponse {

    private boolean connected;
    private String host;
    private int port;
    private String databaseName;
    private String username;
    private String url;
    private String message;
    private String lastError;

    public DbStatusResponse() {
    }

    public DbStatusResponse(boolean connected, String host, int port, String databaseName,
                            String username, String url, String message, String lastError) {
        this.connected = connected;
        this.host = host;
        this.port = port;
        this.databaseName = databaseName;
        this.username = username;
        this.url = url;
        this.message = message;
        this.lastError = lastError;
    }

    public boolean isConnected() {
        return connected;
    }

    public void setConnected(boolean connected) {
        this.connected = connected;
    }

    public String getHost() {
        return host;
    }

    public void setHost(String host) {
        this.host = host;
    }

    public int getPort() {
        return port;
    }

    public void setPort(int port) {
        this.port = port;
    }

    public String getDatabaseName() {
        return databaseName;
    }

    public void setDatabaseName(String databaseName) {
        this.databaseName = databaseName;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getLastError() {
        return lastError;
    }

    public void setLastError(String lastError) {
        this.lastError = lastError;
    }
}
