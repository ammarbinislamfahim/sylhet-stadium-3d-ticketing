package com.sics.server.db;

import com.sics.core.model.MatchEvent;
import com.sics.core.model.Seat;
import com.sics.core.model.SeatStatus;
import com.sics.core.model.StandSection;
import com.sics.core.stadium.SeatCoordinateGenerator;
import com.sics.core.stadium.SylhetStadiumBlueprint;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Ensures MySQL schema tables exist and seeds SICS matches, stands, and 3D seats idempotently. */
public final class SchemaBootstrapper {

    private SchemaBootstrapper() {
    }

    public static void ensureInitialized(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement()) {
            st.execute("""
                CREATE TABLE IF NOT EXISTS matches (
                  id BIGINT PRIMARY KEY AUTO_INCREMENT,
                  title VARCHAR(140) NOT NULL,
                  format_type ENUM('BPL_T20', 'INTL_TEST', 'INTL_ODI', 'INTL_T20I') NOT NULL,
                  match_date DATETIME NOT NULL,
                  venue VARCHAR(120) NOT NULL DEFAULT 'Sylhet International Cricket Stadium'
                )
                """);
            st.execute("""
                CREATE TABLE IF NOT EXISTS stands (
                  id BIGINT PRIMARY KEY AUTO_INCREMENT,
                  match_id BIGINT NOT NULL,
                  code VARCHAR(40) NOT NULL,
                  display_name VARCHAR(100) NOT NULL,
                  price_bdt INT NOT NULL,
                  compass_side VARCHAR(20) NOT NULL,
                  UNIQUE KEY uq_match_stand (match_id, code),
                  CONSTRAINT fk_stands_match FOREIGN KEY (match_id) REFERENCES matches(id) ON DELETE CASCADE
                )
                """);
            st.execute("""
                CREATE TABLE IF NOT EXISTS seats (
                  id BIGINT PRIMARY KEY AUTO_INCREMENT,
                  match_id BIGINT NOT NULL,
                  stand_id BIGINT NOT NULL,
                  block_label VARCHAR(16) NOT NULL,
                  row_label VARCHAR(8) NOT NULL,
                  seat_number INT NOT NULL,
                  pos_x DOUBLE NOT NULL,
                  pos_y DOUBLE NOT NULL,
                  pos_z DOUBLE NOT NULL,
                  status ENUM('AVAILABLE', 'BOOKED') NOT NULL DEFAULT 'AVAILABLE',
                  UNIQUE KEY uq_seat_loc (match_id, stand_id, block_label, row_label, seat_number),
                  INDEX idx_seats_match_stand (match_id, stand_id),
                  CONSTRAINT fk_seats_match FOREIGN KEY (match_id) REFERENCES matches(id) ON DELETE CASCADE,
                  CONSTRAINT fk_seats_stand FOREIGN KEY (stand_id) REFERENCES stands(id) ON DELETE CASCADE
                )
                """);
            st.execute("""
                CREATE TABLE IF NOT EXISTS bookings (
                  id BIGINT PRIMARY KEY AUTO_INCREMENT,
                  booking_ref VARCHAR(32) NOT NULL UNIQUE,
                  match_id BIGINT NOT NULL,
                  seat_id BIGINT NOT NULL,
                  customer_name VARCHAR(100) NOT NULL,
                  customer_phone VARCHAR(30) NOT NULL,
                  price_paid_bdt INT NOT NULL,
                  booked_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                  UNIQUE KEY uq_active_seat (match_id, seat_id),
                  CONSTRAINT fk_bookings_match FOREIGN KEY (match_id) REFERENCES matches(id) ON DELETE CASCADE,
                  CONSTRAINT fk_bookings_seat FOREIGN KEY (seat_id) REFERENCES seats(id) ON DELETE CASCADE
                )
                """);
        }

        if (isEmpty(conn, "SELECT COUNT(*) FROM matches")) {
            seedDefaultData(conn);
        }
    }

    private static boolean isEmpty(Connection conn, String sql) throws SQLException {
        try (Statement st = conn.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            return rs.next() && rs.getLong(1) == 0;
        }
    }

    private static void seedDefaultData(Connection conn) throws SQLException {
        boolean oldAutoCommit = conn.getAutoCommit();
        conn.setAutoCommit(false);
        try {
            String insertMatch = "INSERT INTO matches (id, title, format_type, match_date, venue) VALUES (?, ?, ?, ?, ?)";
            String insertStand = "INSERT INTO stands (match_id, code, display_name, price_bdt, compass_side) VALUES (?, ?, ?, ?, ?)";
            String insertSeat = "INSERT INTO seats (match_id, stand_id, block_label, row_label, seat_number, pos_x, pos_y, pos_z, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

            for (MatchEvent m : SylhetStadiumBlueprint.defaultMatches()) {
                try (PreparedStatement ps = conn.prepareStatement(insertMatch)) {
                    ps.setLong(1, m.getId());
                    ps.setString(2, m.getTitle());
                    ps.setString(3, m.getFormat().name());
                    ps.setString(4, m.getMatchDateIso().replace('T', ' '));
                    ps.setString(5, m.getVenue());
                    ps.executeUpdate();
                }

                List<StandSection> templateStands = SylhetStadiumBlueprint.defaultStandsForMatch(m.getId(), m.getFormat());
                Map<String, Long> realStandIds = new HashMap<>();
                for (StandSection st : templateStands) {
                    try (PreparedStatement ps = conn.prepareStatement(insertStand, Statement.RETURN_GENERATED_KEYS)) {
                        ps.setLong(1, m.getId());
                        ps.setString(2, st.getCode());
                        ps.setString(3, st.getDisplayName());
                        ps.setInt(4, st.getPriceBdt());
                        ps.setString(5, st.getCompassSide());
                        ps.executeUpdate();
                        try (ResultSet keys = ps.getGeneratedKeys()) {
                            if (keys.next()) {
                                realStandIds.put(st.getCode(), keys.getLong(1));
                            }
                        }
                    }
                }

                List<Seat> generatedSeats = SeatCoordinateGenerator.generateSeatsForMatch(m.getId(), templateStands);
                try (PreparedStatement ps = conn.prepareStatement(insertSeat)) {
                    for (int i = 0; i < generatedSeats.size(); i++) {
                        Seat s = generatedSeats.get(i);
                        long dbStandId = realStandIds.get(s.getStandCode());
                        SeatStatus status = ((i * 7 + m.getId()) % 17 == 0) ? SeatStatus.BOOKED : SeatStatus.AVAILABLE;
                        ps.setLong(1, m.getId());
                        ps.setLong(2, dbStandId);
                        ps.setString(3, s.getBlockLabel());
                        ps.setString(4, s.getRowLabel());
                        ps.setInt(5, s.getSeatNumber());
                        ps.setDouble(6, s.getPosX());
                        ps.setDouble(7, s.getPosY());
                        ps.setDouble(8, s.getPosZ());
                        ps.setString(9, status.name());
                        ps.addBatch();
                        if (i % 500 == 499) {
                            ps.executeBatch();
                        }
                    }
                    ps.executeBatch();
                }
            }
            conn.commit();
        } catch (SQLException ex) {
            conn.rollback();
            throw ex;
        } finally {
            conn.setAutoCommit(oldAutoCommit);
        }
    }
}
