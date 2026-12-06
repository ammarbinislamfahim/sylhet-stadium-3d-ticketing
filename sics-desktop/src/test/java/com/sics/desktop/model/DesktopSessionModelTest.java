package com.sics.desktop.model;

import com.sics.server.db.DatabaseConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DesktopSessionModelTest {

    @Test
    void fallsBackGracefullyToOfflineDemoWhenMysqlAndServerAreUnreachable() {
        DatabaseConfig badConfig = new DatabaseConfig(
                "jdbc:mysql://127.0.0.1:59999/nope?connectTimeout=250&socketTimeout=250",
                "root", "", 59998, "http://127.0.0.1:59998", "DIRECT_JDBC");

        DesktopSessionModel model = new DesktopSessionModel();
        model.connect(DataSourceMode.DIRECT_JDBC, badConfig);

        assertEquals(DataSourceMode.OFFLINE_DEMO, model.getActiveMode());
        assertFalse(model.getMatches().isEmpty());
        assertFalse(model.getSeats().isEmpty());
        assertTrue(model.getConnectionStatusText().toLowerCase().contains("offline"));
    }
}
