package dao;
import db.DatabaseConnection;
import model.Room;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
/**
 * RoomDAO – Data Access Object for the Room table.
 *
 * UC-02 : getAvailableRooms(), findById(), updateOccupancy()
 * UC-06 : addRoom(), updateStatus()
 * UC-11 : getAllRooms() for dashboard
 */
public class RoomDAO {
    private final Connection connection;
    private boolean pricingColumnsChecked;
    private boolean pricingColumnsAvailable;
    public RoomDAO() {
        this.connection = DatabaseConnection.getInstance().getConnection();
        ensurePricingColumns();
    }
    // UC-02 Allocate Room fetch candidates for scorer
    /**
     * Returns every room with status = 'Available' that still has vacancy.
     * This is the candidate list fed into CompatibilityScorer.
     */
    public List<Room> getAvailableRooms() {

        final String SQL = "SELECT roomId, roomNumber, floor, type, hasAC, hasFood, "
                         + "       maxCapacity, currentOccupancy, "
                         + (pricingColumnsAvailable ? "basePrice, acSurcharge, foodSurcharge, " : "")
                         + "status "
                         + "FROM Room "
                         + "WHERE status = 'Available' "
                         + "  AND currentOccupancy < maxCapacity "
                         + "ORDER BY floor ASC, roomNumber ASC";

        List<Room>        results = new ArrayList<>();
        PreparedStatement pstmt   = null;
        ResultSet         rs      = null;

        try {
            pstmt = connection.prepareStatement(SQL);
            rs    = pstmt.executeQuery();
            while (rs.next()) results.add(mapRow(rs));
            return results;

        } catch (SQLException e) {
            System.err.println("[RoomDAO] ERROR in getAvailableRooms(): " + e.getMessage());
            e.printStackTrace();
            return results;

        } finally {
            DatabaseConnection.close(pstmt, rs);
        }
    }
//Find a room with the primary key
    public Room findById(String roomId) {

        final String SQL = "SELECT roomId, roomNumber, floor, type, hasAC, hasFood, "
                         + "       maxCapacity, currentOccupancy, "
                         + (pricingColumnsAvailable ? "basePrice, acSurcharge, foodSurcharge, " : "")
                         + "status "
                         + "FROM Room WHERE roomId = ?";

        PreparedStatement pstmt = null;
        ResultSet         rs    = null;
        try {
            pstmt = connection.prepareStatement(SQL);
            pstmt.setString(1, roomId);
            rs = pstmt.executeQuery();
            if (rs.next()) return mapRow(rs);
            return null;

        } catch (SQLException e) {
            System.err.println("[RoomDAO] ERROR in findById(): " + e.getMessage());
            e.printStackTrace();
            return null;

        } finally {
            DatabaseConnection.close(pstmt, rs);
        }
    }

    /**
     * Returns all rooms  used by UC-11 dashboard and UC-06 inventory view.
     */
    public List<Room> getAllRooms() {

        final String SQL = "SELECT roomId, roomNumber, floor, type, hasAC, hasFood, "
                         + "       maxCapacity, currentOccupancy, "
                         + (pricingColumnsAvailable ? "basePrice, acSurcharge, foodSurcharge, " : "")
                         + "status "
                         + "FROM Room ORDER BY floor ASC, roomNumber ASC";

        List<Room>        results = new ArrayList<>();
        PreparedStatement pstmt   = null;
        ResultSet         rs      = null;

        try {
            pstmt = connection.prepareStatement(SQL);
            rs    = pstmt.executeQuery();
            while (rs.next()) results.add(mapRow(rs));
            return results;

        } catch (SQLException e) {
            System.err.println("[RoomDAO] ERROR in getAllRooms(): " + e.getMessage());
            e.printStackTrace();
            return results;

        } finally {
            DatabaseConnection.close(pstmt, rs);
        }
    }
    // UC-06  Manage Room Inventory adds a room to the system
    public boolean addRoom(Room room) {

        if (connection == null) {
            System.err.println("[RoomDAO] ERROR: Database connection is not available.");
            return false;
        }
        if (room == null) {
            System.err.println("[RoomDAO] ERROR: Room cannot be null.");
            return false;
        }
        if (room.getRoomId() == null || room.getRoomId().isBlank()
                || room.getRoomNumber() == null || room.getRoomNumber().isBlank()) {
            System.err.println("[RoomDAO] ERROR: Room ID and room number are required.");
            return false;
        }

        try {
            room.setType(room.getType());
        } catch (IllegalArgumentException e) {
            System.err.println("[RoomDAO] ERROR: " + e.getMessage());
            return false;
        }

        int derivedCapacity = Room.capacityForType(room.getType());
        room.setMaxCapacity(derivedCapacity);

        if (room.getCurrentOccupancy() < 0 || room.getCurrentOccupancy() > derivedCapacity) {
            System.err.println("[RoomDAO] ERROR: Current occupancy is out of range for room type " + room.getType());
            return false;
        }
        if (existsByFloorAndRoomNumber(room.getFloor(), room.getRoomNumber(), null)) {
            System.err.println("[RoomDAO] ERROR: Room number " + room.getRoomNumber()
                + " already exists on floor " + room.getFloor() + ".");
            return false;
        }

        final String SQL = pricingColumnsAvailable
            ? "INSERT INTO Room "
            + "(roomId, roomNumber, floor, type, hasAC, hasFood, "
            + " maxCapacity, currentOccupancy, basePrice, acSurcharge, foodSurcharge, status) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)"
            : "INSERT INTO Room "
            + "(roomId, roomNumber, floor, type, hasAC, hasFood, "
            + " maxCapacity, currentOccupancy, status) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

        PreparedStatement pstmt = null;

        try {
            pstmt = connection.prepareStatement(SQL);
            pstmt.setString (1, room.getRoomId());
            pstmt.setString (2, room.getRoomNumber());
            pstmt.setInt    (3, room.getFloor());
            pstmt.setString (4, room.getType());
            pstmt.setBoolean(5, room.isHasAC());
            pstmt.setBoolean(6, room.isHasFood());
            pstmt.setInt    (7, room.getMaxCapacity());
            pstmt.setInt    (8, room.getCurrentOccupancy());
            if (pricingColumnsAvailable) {
                pstmt.setDouble (9, room.getBasePrice());
                pstmt.setDouble (10, room.getAcSurcharge());
                pstmt.setDouble (11, room.getFoodSurcharge());
                pstmt.setString (12, room.getStatus());
            } else {
                pstmt.setString (9, room.getStatus());
            }

            int rows = pstmt.executeUpdate();
            if (rows > 0) {
                System.out.println("[RoomDAO] Room added: " + room.getRoomId()
                                 + " | " + room.getRoomNumber());
                return true;
            }
            return false;

        } catch (SQLException e) {
            System.err.println("[RoomDAO] ERROR in addRoom(): " + e.getMessage());
            e.printStackTrace();
            return false;

        } finally {
            DatabaseConnection.close(pstmt);
        }
    }
//updating room status available, offline, occupied,maintenence,restricted
    public boolean updateStatus(String roomId, String newStatus) {

        Room room = findById(roomId);
        if (room == null) {
            System.err.println("[RoomDAO] WARNING: No room found with id: " + roomId);
            return false;
        }
        if (("Maintenance".equalsIgnoreCase(newStatus) || "Restricted".equalsIgnoreCase(newStatus))
                && room.getCurrentOccupancy() > 0) {
            System.err.println("[RoomDAO] BLOCKED: Cannot mark an occupied room as " + newStatus + ".");
            return false;
        }
        if ("Available".equalsIgnoreCase(newStatus) && room.getCurrentOccupancy() >= room.getMaxCapacity()) {
            System.err.println("[RoomDAO] BLOCKED: A full room cannot be marked Available.");
            return false;
        }

        final String SQL = "UPDATE Room SET status = ? WHERE roomId = ?";

        PreparedStatement pstmt = null;

        try {
            pstmt = connection.prepareStatement(SQL);
            pstmt.setString(1, newStatus);
            pstmt.setString(2, roomId);

            int rows = pstmt.executeUpdate();
            if (rows > 0) {
                System.out.println("[RoomDAO] Status updated → " + roomId + " = " + newStatus);
                return true;
            }
            return false;

        } catch (SQLException e) {
            System.err.println("[RoomDAO] ERROR in updateStatus(): " + e.getMessage());
            e.printStackTrace();
            return false;

        } finally {
            DatabaseConnection.close(pstmt);
        }
    }

    
    // UC-02, UC-07  Called by RoomAllocationDAO after assignment increment occupancy and marks it occupied if filled
    public boolean incrementOccupancy(String roomId) {

        final String SQL = "UPDATE Room "
                         + "SET currentOccupancy = currentOccupancy + 1, "
                         + "    status = CASE "
                         + "               WHEN currentOccupancy + 1 >= maxCapacity THEN 'Occupied' "
                         + "               ELSE 'Available' "
                         + "             END "
                         + "WHERE roomId = ? "
                         + "  AND currentOccupancy < maxCapacity"; // safety guard

        PreparedStatement pstmt = null;

        try {
            pstmt = connection.prepareStatement(SQL);
            pstmt.setString(1, roomId);
            int rows = pstmt.executeUpdate();
            if (rows > 0) {
                System.out.println("[RoomDAO] Occupancy incremented for room: " + roomId);
                return true;
            }
            System.err.println("[RoomDAO] WARNING: Could not increment  room full or not found: " + roomId);
            return false;

        } catch (SQLException e) {
            System.err.println("[RoomDAO] ERROR in incrementOccupancy(): " + e.getMessage());
            e.printStackTrace();
            return false;

        } finally {
            DatabaseConnection.close(pstmt);
        }
    }
    //decrement occupancy and marks it available if occupied
    public boolean decrementOccupancy(String roomId) {

        final String SQL = "UPDATE Room "
                         + "SET currentOccupancy = currentOccupancy - 1, "
                         + "    status = CASE "
                         + "               WHEN status = 'Occupied' THEN 'Available' "
                         + "               ELSE status "
                         + "             END "
                         + "WHERE roomId = ? "
                         + "  AND currentOccupancy > 0"; // safety guard

        PreparedStatement pstmt = null;

        try {
            pstmt = connection.prepareStatement(SQL);
            pstmt.setString(1, roomId);
            int rows = pstmt.executeUpdate();
            if (rows > 0) {
                System.out.println("[RoomDAO] Occupancy decremented for room: " + roomId);
                return true;
            }
            System.err.println("[RoomDAO] WARNING: Could not decrement  room empty or not found: " + roomId);
            return false;

        } catch (SQLException e) {
            System.err.println("[RoomDAO] ERROR in decrementOccupancy(): " + e.getMessage());
            e.printStackTrace();
            return false;

        } finally {
            DatabaseConnection.close(pstmt);
        }
    }
    // Private helpers
    private Room mapRow(ResultSet rs) throws SQLException {
        return new Room(
            rs.getString ("roomId"),
            rs.getString ("roomNumber"),
            rs.getInt    ("floor"),
            rs.getString ("type"),
            rs.getBoolean("hasAC"),
            rs.getBoolean("hasFood"),
            rs.getInt    ("maxCapacity"),
            rs.getInt    ("currentOccupancy"),
            pricingColumnsAvailable ? rs.getDouble("basePrice") : Room.defaultBasePriceForType(rs.getString("type")),
            pricingColumnsAvailable ? rs.getDouble("acSurcharge") : Room.defaultAcSurcharge(),
            pricingColumnsAvailable ? rs.getDouble("foodSurcharge") : Room.defaultFoodSurcharge(),
            rs.getString ("status")
        );
    }
    public boolean existsByFloorAndRoomNumber(int floor, String roomNumber, String excludeRoomId) {
        final String sql =
            "SELECT COUNT(*) FROM Room "
          + "WHERE floor = ? AND roomNumber = ? "
          + (excludeRoomId != null ? "AND roomId <> ?" : "");

        PreparedStatement pstmt = null;
        ResultSet rs = null;
        try {
            pstmt = connection.prepareStatement(sql);
            pstmt.setInt(1, floor);
            pstmt.setString(2, roomNumber);
            if (excludeRoomId != null) {
                pstmt.setString(3, excludeRoomId);
            }
            rs = pstmt.executeQuery();
            return rs.next() && rs.getInt(1) > 0;

        } catch (SQLException e) {
            System.err.println("[RoomDAO] ERROR in existsByFloorAndRoomNumber(): " + e.getMessage());
            e.printStackTrace();
            return false;

        } finally {
            DatabaseConnection.close(pstmt, rs);
        }
    }
    private void ensurePricingColumns() {
        if (pricingColumnsChecked || connection == null) {
            return;
        }
        pricingColumnsChecked = true;

        PreparedStatement checkStmt = null;
        ResultSet rs = null;
        Statement alterStmt = null;

        try {
            checkStmt = connection.prepareStatement(
                "SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS "
              + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'Room' "
              + "AND COLUMN_NAME IN ('basePrice','acSurcharge','foodSurcharge')");
            rs = checkStmt.executeQuery();
            if (rs.next() && rs.getInt(1) == 3) {
                pricingColumnsAvailable = true;
                return;
            }

            alterStmt = connection.createStatement();
            alterStmt.executeUpdate("ALTER TABLE Room "
                + "ADD COLUMN basePrice DOUBLE NOT NULL DEFAULT 0 AFTER currentOccupancy, "
                + "ADD COLUMN acSurcharge DOUBLE NOT NULL DEFAULT 2000 AFTER basePrice, "
                + "ADD COLUMN foodSurcharge DOUBLE NOT NULL DEFAULT 3500 AFTER acSurcharge");
            pricingColumnsAvailable = true;
            System.out.println("[RoomDAO] Added pricing columns to Room table.");

        } catch (SQLException e) {
            pricingColumnsAvailable = false;
            System.err.println("[RoomDAO] WARNING: Could not ensure pricing columns: " + e.getMessage());
        } finally {
            DatabaseConnection.close(checkStmt, rs);
            DatabaseConnection.close(alterStmt);
        }
    }
}
