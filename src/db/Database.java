package db;

import java.sql.*;
import java.util.*;

// Acces a la base de donnees par JDBC. Les requetes sont preparees (pas d'injection SQL).
public class Database {
    private final Connection conn;

    public Database(String url) throws SQLException {
        conn = DriverManager.getConnection(url);
        try (Statement st = conn.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS rooms(room_code VARCHAR(8) PRIMARY KEY, "
                    + "game VARCHAR(30) NOT NULL, status VARCHAR(12) NOT NULL, created BIGINT NOT NULL)");
            st.execute("CREATE TABLE IF NOT EXISTS players(room_code VARCHAR(8) NOT NULL, "
                    + "player_name VARCHAR(30) NOT NULL, seat INT NOT NULL, PRIMARY KEY(room_code, player_name))");
            st.execute("CREATE TABLE IF NOT EXISTS moves(room_code VARCHAR(8) NOT NULL, seq INT NOT NULL, "
                    + "player_name VARCHAR(30) NOT NULL, move_text VARCHAR(100) NOT NULL, PRIMARY KEY(room_code, seq))");
            st.execute("CREATE TABLE IF NOT EXISTS results(room_code VARCHAR(8) PRIMARY KEY, "
                    + "game VARCHAR(30) NOT NULL, winner VARCHAR(30), finished BIGINT NOT NULL)");
        }
    }

    // Au demarrage du serveur, les parties en cours (en memoire) n'existent plus
    public synchronized int abandonOpenRooms() throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE rooms SET status = 'abandoned' WHERE status IN ('waiting', 'playing')")) {
            return ps.executeUpdate();
        }
    }

    public synchronized boolean roomExists(String code) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT 1 FROM rooms WHERE room_code = ?")) {
            ps.setString(1, code);
            try (ResultSet rs = ps.executeQuery()) { return rs.next(); }
        }
    }

    public synchronized void createRoom(String code, String game) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO rooms(room_code, game, status, created) VALUES (?, ?, 'waiting', ?)")) {
            ps.setString(1, code);
            ps.setString(2, game);
            ps.setLong(3, System.currentTimeMillis());
            ps.executeUpdate();
        }
    }

    public synchronized void setStatus(String code, String status) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("UPDATE rooms SET status = ? WHERE room_code = ?")) {
            ps.setString(1, status);
            ps.setString(2, code);
            ps.executeUpdate();
        }
    }

    public synchronized void addPlayer(String code, String name, int seat) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO players(room_code, player_name, seat) VALUES (?, ?, ?)")) {
            ps.setString(1, code);
            ps.setString(2, name);
            ps.setInt(3, seat);
            ps.executeUpdate();
        }
    }

    public synchronized void addMove(String code, int seq, String player, String move) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO moves(room_code, seq, player_name, move_text) VALUES (?, ?, ?, ?)")) {
            ps.setString(1, code);
            ps.setInt(2, seq);
            ps.setString(3, player);
            ps.setString(4, move.length() > 100 ? move.substring(0, 100) : move);
            ps.executeUpdate();
        }
    }

    public synchronized void saveResult(String code, String game, String winner) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO results(room_code, game, winner, finished) VALUES (?, ?, ?, ?)")) {
            ps.setString(1, code);
            ps.setString(2, game);
            ps.setString(3, winner);          // null = pas de gagnant
            ps.setLong(4, System.currentTimeMillis());
            ps.executeUpdate();
        }
    }

    public synchronized List<String> topWinners(int limit) throws SQLException {
        List<String> out = new ArrayList<>();
        for (String[] r : top(limit)) out.add(r[0] + " : " + r[1] + " victoire(s)");
        return out;
    }

    public synchronized List<String[]> top(int limit) throws SQLException {
        List<String[]> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT winner, COUNT(*) AS wins FROM results WHERE winner IS NOT NULL "
                + "GROUP BY winner ORDER BY wins DESC LIMIT ?")) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(new String[]{rs.getString(1), String.valueOf(rs.getInt(2))});
            }
        }
        return out;
    }
}
