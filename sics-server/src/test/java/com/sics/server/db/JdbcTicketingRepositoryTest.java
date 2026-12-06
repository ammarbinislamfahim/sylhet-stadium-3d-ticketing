package com.sics.server.db;

import com.sics.core.model.Booking;
import com.sics.core.model.BookingRequest;
import com.sics.core.model.SeatAlreadyBookedException;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class JdbcTicketingRepositoryTest {

    @Test
    void usesTransactionalForUpdateAndRollsBackOnBookedSeat() {
        List<String> executedSql = new ArrayList<>();
        List<Boolean> autoCommitCalls = new ArrayList<>();
        AtomicBoolean autoCommit = new AtomicBoolean(true);
        AtomicBoolean committed = new AtomicBoolean(false);
        AtomicBoolean rolledBack = new AtomicBoolean(false);
        AtomicBoolean seatAvailable = new AtomicBoolean(true);

        Connection stubConn = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "setAutoCommit" -> {
                            boolean val = (Boolean) args[0];
                            autoCommitCalls.add(val);
                            autoCommit.set(val);
                            return null;
                        }
                        case "getAutoCommit" -> { return autoCommit.get(); }
                        case "commit" -> { committed.set(true); return null; }
                        case "rollback" -> { rolledBack.set(true); return null; }
                        case "close" -> { return null; }
                        case "prepareStatement" -> {
                            String sql = (String) args[0];
                            executedSql.add(sql);
                            return createStubPreparedStatement(sql, seatAvailable);
                        }
                        default -> { return null; }
                    }
                });

        JdbcTicketingRepository repo = new JdbcTicketingRepository(() -> stubConn);
        Booking booking = repo.bookSeat(new BookingRequest(1L, 10001L, "Tariq Islam", "+8801911000000"));
        assertEquals(2000, booking.getPricePaidBdt());
        assertEquals(List.of(false, true), autoCommitCalls);
        assertTrue(committed.get());
        assertFalse(rolledBack.get());
        assertTrue(executedSql.stream().anyMatch(s -> s.toUpperCase().contains("FOR UPDATE")));

        // Second attempt sees BOOKED status -> must rollback and throw SeatAlreadyBookedException
        seatAvailable.set(false);
        committed.set(false);
        rolledBack.set(false);
        assertThrows(SeatAlreadyBookedException.class, () ->
                repo.bookSeat(new BookingRequest(1L, 10001L, "Second User", "+8801911000001")));
        assertTrue(rolledBack.get());
        assertFalse(committed.get());
    }

    private static PreparedStatement createStubPreparedStatement(String sql, AtomicBoolean seatAvailable) {
        return (PreparedStatement) Proxy.newProxyInstance(
                PreparedStatement.class.getClassLoader(),
                new Class<?>[]{PreparedStatement.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "executeQuery" -> createStubResultSet(sql, seatAvailable);
                    case "executeUpdate" -> 1;
                    case "getGeneratedKeys" -> createGeneratedKeysResultSet();
                    case "close", "setLong", "setInt", "setString" -> null;
                    default -> 0;
                });
    }

    private static ResultSet createStubResultSet(String sql, AtomicBoolean seatAvailable) {
        AtomicBoolean nextCalled = new AtomicBoolean(false);
        return (ResultSet) Proxy.newProxyInstance(
                ResultSet.class.getClassLoader(),
                new Class<?>[]{ResultSet.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "next" -> nextCalled.compareAndSet(false, true);
                    case "getString" -> {
                        String col = (String) args[0];
                        if ("status".equals(col)) yield seatAvailable.get() ? "AVAILABLE" : "BOOKED";
                        yield "";
                    }
                    case "getInt" -> 2000;
                    case "getLong" -> 10001L;
                    case "close" -> null;
                    default -> null;
                });
    }

    private static ResultSet createGeneratedKeysResultSet() {
        AtomicBoolean nextCalled = new AtomicBoolean(false);
        return (ResultSet) Proxy.newProxyInstance(
                ResultSet.class.getClassLoader(),
                new Class<?>[]{ResultSet.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "next" -> nextCalled.compareAndSet(false, true);
                    case "getLong" -> 501L;
                    case "close" -> null;
                    default -> null;
                });
    }
}
