package com.sics.server.db;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** JDBC and HTTP server configuration loaded from config/db.properties or environment overrides. */
public final class DatabaseConfig {

    private final String jdbcUrl;
    private final String user;
    private final String password;
    private final int serverPort;
    private final String serverUrl;
    private final String desktopMode;

    public DatabaseConfig(String jdbcUrl, String user, String password,
                          int serverPort, String serverUrl, String desktopMode) {
        this.jdbcUrl = jdbcUrl;
        this.user = user;
        this.password = password;
        this.serverPort = serverPort;
        this.serverUrl = serverUrl;
        this.desktopMode = desktopMode;
    }

    public static DatabaseConfig loadDefault() {
        Path localConfig = Path.of("config", "db.properties");
        Properties props = new Properties();
        if (Files.exists(localConfig)) {
            try (InputStream in = Files.newInputStream(localConfig)) {
                props.load(in);
            } catch (IOException ignored) {
            }
        }
        String url = envOrProp("SICS_DB_URL", props, "db.url",
                "jdbc:mysql://localhost:3306/sics_ticketing?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Dhaka");
        String user = envOrProp("SICS_DB_USER", props, "db.user", "root");
        String pass = envOrProp("SICS_DB_PASSWORD", props, "db.password", "");
        int port = Integer.parseInt(envOrProp("SICS_SERVER_PORT", props, "server.port", "8080"));
        String serverUrl = envOrProp("SICS_SERVER_URL", props, "server.url", "http://localhost:" + port);
        String mode = envOrProp("SICS_DESKTOP_MODE", props, "desktop.mode", "DIRECT_JDBC");
        return new DatabaseConfig(url, user, pass, port, serverUrl, mode);
    }

    private static String envOrProp(String envKey, Properties props, String propKey, String fallback) {
        String env = System.getenv(envKey);
        if (env != null && !env.isBlank()) {
            return env.trim();
        }
        String p = props.getProperty(propKey);
        return (p != null && !p.isBlank()) ? p.trim() : fallback;
    }

    public String getJdbcUrl() { return jdbcUrl; }
    public String getUser() { return user; }
    public String getPassword() { return password; }
    public int getServerPort() { return serverPort; }
    public String getServerUrl() { return serverUrl; }
    public String getDesktopMode() { return desktopMode; }
}
