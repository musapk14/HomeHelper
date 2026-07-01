package dao;

import db.DatabaseConnection;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
public class AuditLogDAO {

    private final Connection connection;

    public AuditLogDAO() {
        this.connection = DatabaseConnection.getInstance().getConnection();
    }
    public boolean log(String eventType, String entityType,
                       String entityId, String performedBy, String details) {

        final String SQL =
            "INSERT INTO AuditLog "
          + "(eventType, entityType, entityId, performedBy, eventTimestamp, details) "
          + "VALUES (?, ?, ?, ?, ?, ?)";

        PreparedStatement pstmt = null;

        try {
            pstmt = connection.prepareStatement(SQL);
            pstmt.setString   (1, eventType);
            pstmt.setString   (2, entityType);
            pstmt.setString   (3, entityId);
            pstmt.setString   (4, performedBy);
            pstmt.setTimestamp(5, Timestamp.valueOf(LocalDateTime.now()));
            pstmt.setString   (6, details);  // nullable — pass null if no context needed

            int rows = pstmt.executeUpdate();
            return rows > 0;

        } catch (SQLException e) {
            System.err.println("[AuditLogDAO] WARNING: Could not write audit log: "
                             + e.getMessage());
            return false;

        } finally {
            DatabaseConnection.close(pstmt);
        }
    }
    public boolean log(String eventType, String entityType,
                       String entityId, String performedBy) {
        return log(eventType, entityType, entityId, performedBy, null);
    }
    public List<AuditEntry> getByEntity(String entityType, String entityId) {
        final String SQL =
            "SELECT logId, eventType, entityType, entityId, "
          + "       performedBy, eventTimestamp, details "
          + "FROM AuditLog "
          + "WHERE entityType = ? AND entityId = ? "
          + "ORDER BY eventTimestamp ASC";

        return queryLogs(SQL, entityType, entityId);
    }
    public List<AuditEntry> getByEventTypeAndRange(String eventType,
                                                    LocalDateTime from,
                                                    LocalDateTime to) {
        final String SQL =
            "SELECT logId, eventType, entityType, entityId, "
          + "       performedBy, eventTimestamp, details "
          + "FROM AuditLog "
          + "WHERE eventType = ? "
          + "  AND eventTimestamp BETWEEN ? AND ? "
          + "ORDER BY eventTimestamp ASC";

        List<AuditEntry>  results = new ArrayList<>();
        PreparedStatement pstmt   = null;
        ResultSet         rs      = null;

        try {
            pstmt = connection.prepareStatement(SQL);
            pstmt.setString   (1, eventType);
            pstmt.setTimestamp(2, Timestamp.valueOf(from));
            pstmt.setTimestamp(3, Timestamp.valueOf(to));
            rs = pstmt.executeQuery();
            while (rs.next()) results.add(mapRow(rs));
            return results;

        } catch (SQLException e) {
            System.err.println("[AuditLogDAO] ERROR in getByEventTypeAndRange(): "
                             + e.getMessage());
            return results;

        } finally {
            DatabaseConnection.close(pstmt, rs);
        }
    }
    public List<AuditEntry> getRecent(int limit) {

        final String SQL =
            "SELECT logId, eventType, entityType, entityId, "
          + "       performedBy, eventTimestamp, details "
          + "FROM AuditLog "
          + "ORDER BY eventTimestamp DESC "
          + "LIMIT ?";

        List<AuditEntry>  results = new ArrayList<>();
        PreparedStatement pstmt   = null;
        ResultSet         rs      = null;

        try {
            pstmt = connection.prepareStatement(SQL);
            pstmt.setInt(1, limit);
            rs = pstmt.executeQuery();
            while (rs.next()) results.add(mapRow(rs));
            return results;

        } catch (SQLException e) {
            System.err.println("[AuditLogDAO] ERROR in getRecent(): " + e.getMessage());
            return results;

        } finally {
            DatabaseConnection.close(pstmt, rs);
        }
    }

    public List<AuditEntry> getFiltered(String eventType, String entityType, String entityId, int limit) {

        StringBuilder sql = new StringBuilder(
            "SELECT logId, eventType, entityType, entityId, "
          + "       performedBy, eventTimestamp, details "
          + "FROM AuditLog WHERE 1=1 ");

        List<String> stringParams = new ArrayList<>();

        if (eventType != null && !eventType.isBlank() && !"All Events".equals(eventType)) {
            sql.append("AND eventType = ? ");
            stringParams.add(eventType);
        }
        if (entityType != null && !entityType.isBlank() && !"All Entities".equals(entityType)) {
            sql.append("AND entityType = ? ");
            stringParams.add(entityType);
        }
        if (entityId != null && !entityId.isBlank()) {
            sql.append("AND entityId = ? ");
            stringParams.add(entityId);
        }

        sql.append("ORDER BY eventTimestamp DESC LIMIT ?");

        List<AuditEntry> results = new ArrayList<>();
        PreparedStatement pstmt = null;
        ResultSet rs = null;

        try {
            pstmt = connection.prepareStatement(sql.toString());
            int i = 1;
            for (String param : stringParams) {
                pstmt.setString(i++, param);
            }
            pstmt.setInt(i, limit);
            rs = pstmt.executeQuery();
            while (rs.next()) results.add(mapRow(rs));
            return results;

        } catch (SQLException e) {
            System.err.println("[AuditLogDAO] ERROR in getFiltered(): " + e.getMessage());
            return results;

        } finally {
            DatabaseConnection.close(pstmt, rs);
        }
    }
    // Private helpers
    private List<AuditEntry> queryLogs(String sql, String... params) {

        List<AuditEntry>  results = new ArrayList<>();
        PreparedStatement pstmt   = null;
        ResultSet         rs      = null;

        try {
            pstmt = connection.prepareStatement(sql);
            for (int i = 0; i < params.length; i++) {
                pstmt.setString(i + 1, params[i]);
            }
            rs = pstmt.executeQuery();
            while (rs.next()) results.add(mapRow(rs));
            return results;

        } catch (SQLException e) {
            System.err.println("[AuditLogDAO] ERROR in queryLogs(): " + e.getMessage());
            return results;

        } finally {
            DatabaseConnection.close(pstmt, rs);
        }
    }

    private AuditEntry mapRow(ResultSet rs) throws SQLException {
        Timestamp timestamp = rs.getTimestamp("eventTimestamp");
        return new AuditEntry(
            rs.getLong     ("logId"),
            rs.getString   ("eventType"),
            rs.getString   ("entityType"),
            rs.getString   ("entityId"),
            rs.getString   ("performedBy"),
            timestamp != null ? timestamp.toLocalDateTime() : null,
            rs.getString   ("details")
        );
    }
    public static class AuditEntry {

        private final long          logId;
        private final String        eventType;
        private final String        entityType;
        private final String        entityId;
        private final String        performedBy;
        private final LocalDateTime eventTimestamp;
        private final String        details;

        public AuditEntry(long logId, String eventType, String entityType,
                          String entityId, String performedBy,
                          LocalDateTime eventTimestamp, String details) {
            this.logId          = logId;
            this.eventType      = eventType;
            this.entityType     = entityType;
            this.entityId       = entityId;
            this.performedBy    = performedBy;
            this.eventTimestamp = eventTimestamp;
            this.details        = details;
        }

        public long          getLogId()          { return logId;          }
        public String        getEventType()      { return eventType;      }
        public String        getEntityType()     { return entityType;     }
        public String        getEntityId()       { return entityId;       }
        public String        getPerformedBy()    { return performedBy;    }
        public LocalDateTime getEventTimestamp() { return eventTimestamp; }
        public String        getDetails()        { return details;        }

        @Override
        public String toString() {
            return String.format("[%s] %-28s | %s#%s | by=%s",
                eventTimestamp, eventType, entityType, entityId, performedBy);
        }
    }
}
