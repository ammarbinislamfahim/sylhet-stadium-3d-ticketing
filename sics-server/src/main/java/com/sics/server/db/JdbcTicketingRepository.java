package com.sics.server.db;

import com.sics.core.model.Booking;
import com.sics.core.model.BookingRequest;
import com.sics.core.model.MatchEvent;
import com.sics.core.model.MatchFormat;
import com.sics.core.model.Seat;
import com.sics.core.model.SeatAlreadyBookedException;
import com.sics.core.model.SeatStatus;
import com.sics.core.model.StandSection;
import com.sics.core.repo.TicketingRepository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * MySQL JDBC implementation of TicketingRepository using FOR UPDATE row locking for double-booking safety.
 */
public final class JdbcTicketingRepository implements TicketingRepository {

    private final Supplier<Connection> connectionSupplier;

    public JdbcTicketingRepository(Supplier<Connection> connectionSupplier) {
        this.connectionSupplier = connectionSupplier;
    }

    @Override
    public List<MatchEvent> listMatches() {
        String sql = "SELECT id, title, format_type, DATE_FORMAT(match_date, '%Y-%m-%dT%H:%i:%s') AS dt, venue FROM matches ORDER BY match_date ASC";
        List<MatchEvent> list = new ArrayList<>();
        try (Connection conn = connectionSupplier.get();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new MatchEvent(
                        rs.getLong("id"),
                        rs.getString("title"),
                        MatchFormat.valueOf(rs.getString("format_type")),
                        rs.getString("dt"),
                        rs.getString("venue")
                ));
            }
            return list;
        } catch (SQLException ex) {
            throw new RuntimeException("Database error listing matches: " + ex.getMessage(), ex);
        }
    }

    @Override
    public List<StandSection> listStands(long matchId) {
        String sql = """
            SELECT st.id, st.match_id, st.code, st.display_name, st.price_bdt, st.compass_side,
                   COUNT(s.id) AS total_seats,
                   COALESCE(SUM(CASE WHEN s.status = 'AVAILABLE' THEN 1 ELSE 0 END), 0) AS avail_seats
            FROM stands st
            LEFT JOIN seats s ON s.stand_id = st.id AND s.match_id = st.match_id
            WHERE st.match_id = ?
            GROUP BY st.id, st.match_id, st.code, st.display_name, st.price_bdt, st.compass_side
            ORDER BY st.price_bdt DESC, st.id ASC
            """;
        List<StandSection> list = new ArrayList<>();
        try (Connection conn = connectionSupplier.get();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, matchId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new StandSection(
                            rs.getLong("id"),
                            rs.getLong("match_id"),
                            rs.getString("code"),
                            rs.getString("display_name"),
                            rs.getInt("price_bdt"),
                            rs.getString("compass_side"),
                            rs.getInt("total_seats"),
                            rs.getInt("avail_seats")
                    ));
                }
            }
            if (list.isEmpty()) {
                throw new IllegalArgumentException("Unknown match id: " + matchId);
            }
            return list;
        } catch (SQLException ex) {
            throw new RuntimeException("Database error listing stands: " + ex.getMessage(), ex);
        }
    }

    @Override
    public List<Seat> listSeats(long matchId, String standCode) {
        boolean filterStand = standCode != null && !standCode.isBlank();
        String sql = """
            SELECT s.id, s.match_id, s.stand_id, st.code, st.display_name,
                   s.block_label, s.row_label, s.seat_number, st.price_bdt,
                   s.pos_x, s.pos_y, s.pos_z, s.status
            FROM seats s
            JOIN stands st ON s.stand_id = st.id
            WHERE s.match_id = ?
            """ + (filterStand ? " AND st.code = ? " : "") + " ORDER BY s.id ASC";

        List<Seat> list = new ArrayList<>();
        try (Connection conn = connectionSupplier.get();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, matchId);
            if (filterStand) {
                ps.setString(2, standCode);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new Seat(
                            rs.getLong("id"),
                            rs.getLong("match_id"),
                            rs.getLong("stand_id"),
                            rs.getString("code"),
                            rs.getString("display_name"),
                            rs.getString("block_label"),
                            rs.getString("row_label"),
                            rs.getInt("seat_number"),
                            rs.getInt("price_bdt"),
                            rs.getDouble("pos_x"),
                            rs.getDouble("pos_y"),
                            rs.getDouble("pos_z"),
                            SeatStatus.valueOf(rs.getString("status"))
                    ));
                }
            }
            return list;
        } catch (SQLException ex) {
            throw new RuntimeException("Database error listing seats: " + ex.getMessage(), ex);
        }
    }

    @Override
    public Booking bookSeat(BookingRequest request) {
        String lockSql = """
            SELECT s.status, st.price_bdt
            FROM seats s
            JOIN stands st ON s.stand_id = st.id
            WHERE s.id = ? AND s.match_id = ?
            FOR UPDATE
            """;
        String updateSeatSql = "UPDATE seats SET status = 'BOOKED' WHERE id = ? AND match_id = ?";
        String insertBookingSql = """
            INSERT INTO bookings (booking_ref, match_id, seat_id, customer_name, customer_phone, price_paid_bdt)
            VALUES (?, ?, ?, ?, ?, ?)
            """;

        try (Connection conn = connectionSupplier.get()) {
            boolean oldAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                String currentStatus;
                int priceBdt;
                try (PreparedStatement lockPs = conn.prepareStatement(lockSql)) {
                    lockPs.setLong(1, request.getSeatId());
                    lockPs.setLong(2, request.getMatchId());
                    try (ResultSet rs = lockPs.executeQuery()) {
                        if (!rs.next()) {
                            throw new IllegalArgumentException("Seat not found for match");
                        }
                        currentStatus = rs.getString("status");
                        priceBdt = rs.getInt("price_bdt");
                    }
                }

                if (!SeatStatus.AVAILABLE.name().equals(currentStatus)) {
                    throw new SeatAlreadyBookedException("Seat already booked (id=" + request.getSeatId() + ")");
                }

                try (PreparedStatement updPs = conn.prepareStatement(updateSeatSql)) {
                    updPs.setLong(1, request.getSeatId());
                    updPs.setLong(2, request.getMatchId());
                    updPs.executeUpdate();
                }

                String ref = "SICS-" + request.getMatchId() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
                long bookingId = 0L;
                try (PreparedStatement insPs = conn.prepareStatement(insertBookingSql, Statement.RETURN_GENERATED_KEYS)) {
                    insPs.setString(1, ref);
                    insPs.setLong(2, request.getMatchId());
                    insPs.setLong(3, request.getSeatId());
                    insPs.setString(4, request.getCustomerName());
                    insPs.setString(5, request.getCustomerPhone());
                    insPs.setInt(6, priceBdt);
                    insPs.executeUpdate();
                    try (ResultSet keys = insPs.getGeneratedKeys()) {
                        if (keys.next()) {
                            bookingId = keys.getLong(1);
                        }
                    }
                }

                conn.commit();
                return new Booking(bookingId, ref, request.getMatchId(), request.getSeatId(),
                        request.getCustomerName(), request.getCustomerPhone(), priceBdt, Instant.now().toString());
            } catch (RuntimeException | SQLException ex) {
                try {
                    conn.rollback();
                } catch (SQLException ignored) {
                }
                if (ex instanceof SeatAlreadyBookedException) {
                    throw (SeatAlreadyBookedException) ex;
                }
                if (ex instanceof IllegalArgumentException) {
                    throw (IllegalArgumentException) ex;
                }
                throw new RuntimeException("Booking failed: " + ex.getMessage(), ex);
            } finally {
                try {
                    conn.setAutoCommit(oldAutoCommit);
                } catch (SQLException ignored) {
                }
            }
        } catch (SQLException ex) {
            throw new RuntimeException("Connection error during booking: " + ex.getMessage(), ex);
        }
    }
}
