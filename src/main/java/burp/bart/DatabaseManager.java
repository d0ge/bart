package burp.bart;

import java.sql.*;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DatabaseManager implements AutoCloseable {
    private final Connection conn;

    public DatabaseManager(String dbPath) throws SQLException {
        conn = DriverManager.getConnection("jdbc:sqlite:" + dbPath);
        conn.setAutoCommit(true);
    }

    public synchronized void initSchema() throws SQLException {
        try (Statement st = conn.createStatement()) {
            st.execute("PRAGMA journal_mode=WAL");
            st.executeUpdate("""
                CREATE TABLE IF NOT EXISTS organizer_items (
                    organizer_id INTEGER PRIMARY KEY,
                    url TEXT NOT NULL,
                    annotations TEXT,
                    method TEXT,
                    status_code INTEGER,
                    status TEXT NOT NULL DEFAULT 'pending',
                    attempts INTEGER NOT NULL DEFAULT 0,
                    last_attempt_at TEXT,
                    completed_at TEXT,
                    worker_success INTEGER,
                    validator_success INTEGER,
                    created_at TEXT NOT NULL,
                    updated_at TEXT NOT NULL
                )
                """);
            st.executeUpdate("""
                CREATE TABLE IF NOT EXISTS phase_outputs (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    organizer_id INTEGER NOT NULL,
                    phase TEXT NOT NULL,
                    attempt INTEGER NOT NULL,
                    prompt TEXT NOT NULL,
                    output TEXT NOT NULL,
                    signal TEXT,
                    error TEXT,
                    success INTEGER NOT NULL,
                    started_at TEXT NOT NULL,
                    completed_at TEXT NOT NULL,
                    duration_seconds REAL,
                    FOREIGN KEY (organizer_id) REFERENCES organizer_items(organizer_id)
                )
                """);
            st.executeUpdate("""
                CREATE INDEX IF NOT EXISTS idx_organizer_items_status
                ON organizer_items(status)
                """);
            st.executeUpdate("""
                CREATE INDEX IF NOT EXISTS idx_phase_outputs_organizer
                ON phase_outputs(organizer_id, phase)
                """);
            // Crash recovery: reset any stuck 'processing' items
            st.executeUpdate("UPDATE organizer_items SET status = 'pending' WHERE status = 'processing'");
        }
    }

    public synchronized void syncItems(List<Map<String, Object>> items) throws SQLException {
        String now = Instant.now().toString();
        String checkSql = "SELECT organizer_id FROM organizer_items WHERE organizer_id = ?";
        String insertSql = """
            INSERT INTO organizer_items
            (organizer_id, url, annotations, method, status_code, status, attempts, created_at, updated_at)
            VALUES (?, ?, ?, ?, ?, 'pending', 0, ?, ?)
            """;

        try (PreparedStatement check = conn.prepareStatement(checkSql);
             PreparedStatement insert = conn.prepareStatement(insertSql)) {
            for (Map<String, Object> item : items) {
                Object idObj = item.get("id");
                if (idObj == null) continue;
                int id = ((Number) idObj).intValue();

                check.setInt(1, id);
                try (ResultSet rs = check.executeQuery()) {
                    if (rs.next()) continue; // already exists
                }

                insert.setInt(1, id);
                insert.setString(2, objStr(item.get("url")));
                insert.setString(3, objStr(item.get("annotations")));
                insert.setString(4, objStr(item.get("method")));
                Object sc = item.get("status_code");
                if (sc != null) insert.setInt(5, ((Number) sc).intValue());
                else insert.setNull(5, Types.INTEGER);
                insert.setString(6, now);
                insert.setString(7, now);
                insert.executeUpdate();
            }
        }
    }

    public synchronized Map<String, Object> getNextPending(int maxAttempts) throws SQLException {
        String sql = """
            SELECT organizer_id, url, annotations, method, status_code, attempts
            FROM organizer_items
            WHERE status = 'pending' OR (status = 'failed' AND attempts < ?)
            ORDER BY organizer_id
            LIMIT 1
            """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, maxAttempts);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                Map<String, Object> row = new HashMap<>();
                row.put("organizer_id", rs.getInt("organizer_id"));
                row.put("url", rs.getString("url"));
                row.put("annotations", rs.getString("annotations"));
                row.put("method", rs.getString("method"));
                row.put("status_code", rs.getObject("status_code"));
                row.put("attempts", rs.getInt("attempts"));
                return row;
            }
        }
    }

    public synchronized void markProcessing(int organizerId) throws SQLException {
        String now = Instant.now().toString();
        try (PreparedStatement ps = conn.prepareStatement("""
            UPDATE organizer_items
            SET status = 'processing', attempts = attempts + 1,
                last_attempt_at = ?, updated_at = ?
            WHERE organizer_id = ?
            """)) {
            ps.setString(1, now);
            ps.setString(2, now);
            ps.setInt(3, organizerId);
            ps.executeUpdate();
        }
    }

    public synchronized void markCompleted(int organizerId, boolean workerOk, boolean validatorOk) throws SQLException {
        String now = Instant.now().toString();
        try (PreparedStatement ps = conn.prepareStatement("""
            UPDATE organizer_items
            SET status = 'completed', completed_at = ?, updated_at = ?,
                worker_success = ?, validator_success = ?
            WHERE organizer_id = ?
            """)) {
            ps.setString(1, now);
            ps.setString(2, now);
            ps.setInt(3, workerOk ? 1 : 0);
            ps.setInt(4, validatorOk ? 1 : 0);
            ps.setInt(5, organizerId);
            ps.executeUpdate();
        }
    }

    public synchronized void markFailed(int organizerId) throws SQLException {
        String now = Instant.now().toString();
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE organizer_items SET status = 'failed', updated_at = ? WHERE organizer_id = ?")) {
            ps.setString(1, now);
            ps.setInt(2, organizerId);
            ps.executeUpdate();
        }
    }

    public synchronized void savePhaseOutput(int organizerId, String phase, int attempt,
                                 String prompt, String output, String signal, String error,
                                 boolean success, Instant startedAt, Instant completedAt) throws SQLException {
        double duration = (completedAt.toEpochMilli() - startedAt.toEpochMilli()) / 1000.0;
        try (PreparedStatement ps = conn.prepareStatement("""
            INSERT INTO phase_outputs
            (organizer_id, phase, attempt, prompt, output, signal, error, success,
             started_at, completed_at, duration_seconds)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """)) {
            ps.setInt(1, organizerId);
            ps.setString(2, phase);
            ps.setInt(3, attempt);
            ps.setString(4, prompt);
            ps.setString(5, output);
            ps.setString(6, signal);
            ps.setString(7, error);
            ps.setInt(8, success ? 1 : 0);
            ps.setString(9, startedAt.toString());
            ps.setString(10, completedAt.toString());
            ps.setDouble(11, duration);
            ps.executeUpdate();
        }
    }

    @Override
    public synchronized void close() throws SQLException {
        conn.close();
    }

    private static String objStr(Object o) {
        return o != null ? o.toString() : "";
    }
}
