package com.sics.desktop.model;

/** Active persistence source for the desktop application. */
public enum DataSourceMode {
    DIRECT_JDBC("MySQL JDBC"),
    SERVER_SYNC("Server Sync (HTTP)"),
    OFFLINE_DEMO("Offline Demo");

    private final String badgeLabel;

    DataSourceMode(String badgeLabel) {
        this.badgeLabel = badgeLabel;
    }

    public String getBadgeLabel() {
        return badgeLabel;
    }
}
