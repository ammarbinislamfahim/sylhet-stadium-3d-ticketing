package com.sics.server.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.function.Supplier;

/** Creates JDBC connections to MySQL / MariaDB using mysql-connector-j. */
public final class MySqlConnectionFactory implements Supplier<Connection> {

    private final DatabaseConfig config;

    public MySqlConnectionFactory(DatabaseConfig config) {
        this.config = config;
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException ex) {
            throw new IllegalStateException("MySQL JDBC driver not found on classpath", ex);
        }
    }

    public Connection openConnection() throws SQLException {
        return DriverManager.getConnection(config.getJdbcUrl(), config.getUser(), config.getPassword());
    }

    @Override
    public Connection get() {
        try {
            return openConnection();
        } catch (SQLException ex) {
            throw new RuntimeException("Failed to open MySQL JDBC connection: " + ex.getMessage(), ex);
        }
    }
}
