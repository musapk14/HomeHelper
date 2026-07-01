package dao;

import db.DatabaseConnection;
import model.Room;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
 // RoomAllocationDAO Data Access Object for the RoomAllocation table.
public class RoomAllocationDAO {

    private final Connection connection;

    public RoomAllocationDAO() {
        this.connection = DatabaseConnection.getInstance().getConnection();
    }
    // UC02 Confirm Room Allocation
    public boolean createAllocation(String allocationId, String residentId,
                                String roomId, double compatibilityScore) {

    //GUARD Only Verified residents 
    final String STATUS_CHECK = "SELECT status FROM Resident WHERE residentId = ?";
    PreparedStatement statusStmt = null;
    ResultSet         statusRs   = null;
    try {
        statusStmt = connection.prepareStatement(STATUS_CHECK);
        statusStmt.setString(1, residentId);
        statusRs = statusStmt.executeQuery();
        if (statusRs.next()) {
            String status = statusRs.getString("status");
            if (!"Verified".equalsIgnoreCase(status)) {
                System.err.println("[RoomAllocationDAO] BLOCKED: Resident "
                    + residentId + " has status '" + status
                    + "' — only Verified residents can be allocated a room.");
                return false;
            }
        } else {
            System.err.println("[RoomAllocationDAO] BLOCKED: Resident not found: " + residentId);
            return false;
        }
    } catch (SQLException e) {
        System.err.println("[RoomAllocationDAO] ERROR in status check: " + e.getMessage());
        return false;
    } finally {
        DatabaseConnection.close(statusStmt, statusRs);
    }
    //  GUARD Block double active allocation
    final String ACTIVE_CHECK =
        "SELECT COUNT(*) FROM RoomAllocation WHERE residentId = ? AND status = 'Active'";
    PreparedStatement activeStmt = null;
    ResultSet         activeRs   = null;
    try {
        activeStmt = connection.prepareStatement(ACTIVE_CHECK);
        activeStmt.setString(1, residentId);
        activeRs = activeStmt.executeQuery();
        if (activeRs.next() && activeRs.getInt(1) > 0) {
            System.err.println("[RoomAllocationDAO] BLOCKED: Resident "
                + residentId + " already has an active allocation. End it before assigning a new room.");
            return false;
        }
    } catch (SQLException e) {
        System.err.println("[RoomAllocationDAO] ERROR in active allocation check: " + e.getMessage());
        return false;
    } finally {
        DatabaseConnection.close(activeStmt, activeRs);
    }
    final String INSERT_SQL =
        "INSERT INTO RoomAllocation "
      + "(allocationId, residentId, roomId, startDate, endDate, compatibilityScore, status) "
      + "VALUES (?, ?, ?, ?, NULL, ?, 'Active')";
    final String UPDATE_ROOM =
        "UPDATE Room "
      + "SET currentOccupancy = currentOccupancy + 1, "
      + "    status = CASE WHEN currentOccupancy + 1 >= maxCapacity "
      + "                  THEN 'Occupied' ELSE 'Available' END "
      + "WHERE roomId = ? AND currentOccupancy < maxCapacity";
    PreparedStatement insertStmt = null;
    PreparedStatement updateStmt = null;
    try {
        connection.setAutoCommit(false);

        insertStmt = connection.prepareStatement(INSERT_SQL);
        insertStmt.setString(1, allocationId);
        insertStmt.setString(2, residentId);
        insertStmt.setString(3, roomId);
        insertStmt.setDate  (4, Date.valueOf(LocalDate.now()));
        insertStmt.setDouble(5, compatibilityScore);
        insertStmt.executeUpdate();
        updateStmt = connection.prepareStatement(UPDATE_ROOM);
        updateStmt.setString(1, roomId);
        int roomRows = updateStmt.executeUpdate();
        if (roomRows == 0) {
            connection.rollback();
            System.err.println("[RoomAllocationDAO] Allocation rolled back — room full or not found: " + roomId);
            return false;
        }
        connection.commit();
        System.out.println("[RoomAllocationDAO] Allocation committed: "
                         + residentId + " → " + roomId
                         + " (score=" + String.format("%.1f", compatibilityScore) + ")");
        return true;

    } catch (SQLException e) {
        try { connection.rollback(); } catch (SQLException ex) { ex.printStackTrace(); }
        System.err.println("[RoomAllocationDAO] ERROR in createAllocation(): " + e.getMessage());
        e.printStackTrace();
        return false;

    } finally {
        try { connection.setAutoCommit(true); } catch (SQLException e) { e.printStackTrace(); }
        DatabaseConnection.close(insertStmt);
        DatabaseConnection.close(updateStmt);
    }
}
    // UC-07 — Room Transfer (atomic swap)
    public boolean transferResident(String currentAllocationId, String oldRoomId,
                                String newAllocationId, String residentId,
                                String newRoomId, double newScore) {

    final String END_OLD =
        "UPDATE RoomAllocation "
      + "SET endDate = ?, status = 'Transferred' "
      + "WHERE allocationId = ? AND status = 'Active'";
    final String DECREMENT_OLD_ROOM =
        "UPDATE Room SET currentOccupancy = currentOccupancy - 1, "
      + "  status = CASE WHEN status = 'Occupied' THEN 'Available' ELSE status END "
      + "WHERE roomId = ? AND currentOccupancy > 0";
    final String INSERT_NEW =
        "INSERT INTO RoomAllocation "
      + "(allocationId, residentId, roomId, startDate, endDate, compatibilityScore, status) "
      + "VALUES (?, ?, ?, ?, NULL, ?, 'Active')";

    final String INCREMENT_NEW_ROOM =
        "UPDATE Room "
      + "SET currentOccupancy = currentOccupancy + 1, "
      + "    status = CASE WHEN currentOccupancy + 1 >= maxCapacity "
      + "                  THEN 'Occupied' ELSE 'Available' END "
      + "WHERE roomId = ? AND currentOccupancy < maxCapacity";

    PreparedStatement s1 = null, s2 = null, s3 = null, s4 = null;

    try {
        connection.setAutoCommit(false);

        s1 = connection.prepareStatement(END_OLD);
        s1.setDate  (1, Date.valueOf(LocalDate.now()));
        s1.setString(2, currentAllocationId);
        int endedRows = s1.executeUpdate();
        //  GUARD If 0 rows updated, the allocation wasn't Active roll back 
        if (endedRows == 0) {
            connection.rollback();
            System.err.println("[RoomAllocationDAO] Transfer rolled back — allocation '"
                + currentAllocationId + "' is not Active (already Transferred or not found).");
            return false;
        }
        s2 = connection.prepareStatement(DECREMENT_OLD_ROOM);
        s2.setString(1, oldRoomId);
        s2.executeUpdate();

        s3 = connection.prepareStatement(INSERT_NEW);
        s3.setString(1, newAllocationId);
        s3.setString(2, residentId);
        s3.setString(3, newRoomId);
        s3.setDate  (4, Date.valueOf(LocalDate.now()));
        s3.setDouble(5, newScore);
        s3.executeUpdate();

        s4 = connection.prepareStatement(INCREMENT_NEW_ROOM);
        s4.setString(1, newRoomId);
        int newRoomRows = s4.executeUpdate();

        if (newRoomRows == 0) {
            connection.rollback();
            System.err.println("[RoomAllocationDAO] Transfer rolled back — new room full: " + newRoomId);
            return false;
        }
        connection.commit();
        System.out.println("[RoomAllocationDAO] Transfer committed: "
                         + residentId + " | " + oldRoomId + " → " + newRoomId);
        return true;
    } 
    catch (SQLException e) {
        try { connection.rollback(); } catch (SQLException ex) { ex.printStackTrace(); }
        System.err.println("[RoomAllocationDAO] ERROR in transferResident(): " + e.getMessage());
        e.printStackTrace();
        return false;

    } finally {
        try { connection.setAutoCommit(true); } catch (SQLException e) { e.printStackTrace(); }
        DatabaseConnection.close(s1);
        DatabaseConnection.close(s2);
        DatabaseConnection.close(s3);
        DatabaseConnection.close(s4);
    }
}
    // Lookup helpers
    public String getActiveAllocationId(String residentId) {

        final String SQL =
            "SELECT allocationId FROM RoomAllocation "
          + "WHERE residentId = ? AND status = 'Active' LIMIT 1";
        PreparedStatement pstmt = null;
        ResultSet         rs    = null;
        try {
            pstmt = connection.prepareStatement(SQL);
            pstmt.setString(1, residentId);
            rs = pstmt.executeQuery();
            if (rs.next()) return rs.getString("allocationId");
            return null;
        } catch (SQLException e) {
            System.err.println("[RoomAllocationDAO] ERROR in getActiveAllocationId(): " + e.getMessage());
            e.printStackTrace();
            return null;

        } finally {
            DatabaseConnection.close(pstmt, rs);
        }
    }

    /**
     * Returns all residentsids currently assigned to a specific room.
     * This is Used by CompatibilityScorer to evaluate roommate compatibility.
     */
    public List<String> getResidentIdsInRoom(String roomId) {
        final String SQL =
            "SELECT residentId FROM RoomAllocation "
          + "WHERE roomId = ? AND status = 'Active'";

        List<String>      results = new ArrayList<>();
        PreparedStatement pstmt   = null;
        ResultSet         rs      = null;

        try {
            pstmt = connection.prepareStatement(SQL);
            pstmt.setString(1, roomId);
            rs = pstmt.executeQuery();
            while (rs.next()) results.add(rs.getString("residentId"));
            return results;

        } catch (SQLException e) {
            System.err.println("[RoomAllocationDAO] ERROR in getResidentIdsInRoom(): " + e.getMessage());
            e.printStackTrace();
            return results;

        } finally {
            DatabaseConnection.close(pstmt, rs);
        }
    }
}
