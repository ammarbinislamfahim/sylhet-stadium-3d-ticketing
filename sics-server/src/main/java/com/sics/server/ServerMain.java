package com.sics.server;

import com.sics.core.repo.InMemoryTicketingRepository;
import com.sics.core.repo.TicketingRepository;
import com.sics.server.api.TicketingHttpServer;
import com.sics.server.db.DatabaseConfig;
import com.sics.server.db.JdbcTicketingRepository;
import com.sics.server.db.MySqlConnectionFactory;
import com.sics.server.db.SchemaBootstrapper;

import java.sql.Connection;

/** Entry point for SICS REST Bridge Server backed by MySQL JDBC (with optional --demo fallback). */
public final class ServerMain {

    public static void main(String[] args) throws Exception {
        DatabaseConfig config = DatabaseConfig.loadDefault();
        boolean forceDemo = args.length > 0 && "--demo".equalsIgnoreCase(args[0]);

        TicketingRepository repo;
        if (!forceDemo) {
            try {
                MySqlConnectionFactory factory = new MySqlConnectionFactory(config);
                try (Connection conn = factory.openConnection()) {
                    SchemaBootstrapper.ensureInitialized(conn);
                }
                repo = new JdbcTicketingRepository(factory);
                System.out.println("[SICS-SERVER] Connected to MySQL via JDBC: " + config.getJdbcUrl());
            } catch (Exception ex) {
                System.err.println("[SICS-SERVER] MySQL unavailable (" + ex.getMessage() + "), falling back to InMemory demo mode.");
                repo = InMemoryTicketingRepository.createDefault();
            }
        } else {
            repo = InMemoryTicketingRepository.createDefault();
            System.out.println("[SICS-SERVER] Running in explicit --demo InMemory mode.");
        }

        TicketingHttpServer httpServer = new TicketingHttpServer(repo, config.getServerPort());
        httpServer.start();
        System.out.println("[SICS-SERVER] Listening on http://0.0.0.0:" + httpServer.getPort() + "/api/health");
    }
}
