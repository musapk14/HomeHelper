package dao;

import db.DatabaseConnection;
import model.Resident;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
 // ResidentDAO Data Access Object for the Resident table.
public class ResidentDAO extends BaseDAO {
    public ResidentDAO() { super(); }
    // UC01 Register and Verify Resident
    public boolean registerResident(Resident resident) throws DuplicateEmailException {
        // UC-01 Extension Duplicate registration System blocks it
        if (isEmailAlreadyRegistered(resident.getEmail())) {
            throw new DuplicateEmailException(
                "Registration blocked: email '" + resident.getEmail() + "' already exists."
            );
        }
        final String SQL = "INSERT INTO Resident "
                         + "(residentId, name, email, gender, status, enrollmentDate) "
                         + "VALUES (?, ?, ?, ?, ?, ?)";

        PreparedStatement pstmt = null;
        try {
            pstmt = connection.prepareStatement(SQL);
            pstmt.setString(1, resident.getResidentId());
            pstmt.setString(2, resident.getName());
            pstmt.setString(3, resident.getEmail());
            pstmt.setString(4, resident.getGender());
            pstmt.setString(5, "Pending");                          // Always Pending on creation
            pstmt.setDate  (6, Date.valueOf(resident.getEnrollmentDate()));
            int rowsAffected = pstmt.executeUpdate();
            if (rowsAffected > 0) {
                System.out.println("[ResidentDAO] Registered: " + resident.getResidentId()
                                 + " | " + resident.getName());
                return true;
            }
            return false;
        } catch (SQLException e) {
            System.err.println("[ResidentDAO] ERROR in registerResident(): " + e.getMessage());
            e.printStackTrace();
            return false;

        } finally {
            DatabaseConnection.close(pstmt);
        }
    }
    // UC-01  Update Status (Verified / Flagged)
    // UC-12  Manage Resident Account and Status
    public boolean updateStatus(String residentId, String newStatus) {
        final String SQL = "UPDATE Resident SET status = ? WHERE residentId = ?";
        PreparedStatement pstmt = null;
        try {
            pstmt = connection.prepareStatement(SQL);
            pstmt.setString(1, newStatus);
            pstmt.setString(2, residentId);
            int rowsAffected = pstmt.executeUpdate();
            if (rowsAffected > 0) {
                System.out.println("[ResidentDAO] Status updated  " + residentId
                                 + " = " + newStatus);
                return true;
            } else {
                System.err.println("[ResidentDAO] WARNING: No resident found with id: " + residentId);
                return false;
            }
        } catch (SQLException e) {
            System.err.println("[ResidentDAO] ERROR in updateStatus(): " + e.getMessage());
            e.printStackTrace();
            return false;

        } finally {
            DatabaseConnection.close(pstmt);
        }
    }
    // Lookup helpers 
    public Resident findById(String residentId) {

        final String SQL = "SELECT residentId, name, email, gender, status, enrollmentDate "
                         + "FROM Resident WHERE residentId = ?";

        PreparedStatement pstmt = null;
        ResultSet         rs    = null;

        try {
            pstmt = connection.prepareStatement(SQL);
            pstmt.setString(1, residentId);
            rs = pstmt.executeQuery();

            if (rs.next()) {
                return mapRowToResident(rs);
            }
            return null;

        } catch (SQLException e) {
            System.err.println("[ResidentDAO] ERROR in findById(): " + e.getMessage());
            e.printStackTrace();
            return null;

        } finally {
            DatabaseConnection.close(pstmt, rs);
        }
    }
    public List<Resident> getAllResidents() {

        final String SQL = "SELECT residentId, name, email, gender, status, enrollmentDate "
                         + "FROM Resident ORDER BY enrollmentDate DESC";

        List<Resident>    results = new ArrayList<>();
        PreparedStatement pstmt   = null;
        ResultSet         rs      = null;

        try {
            pstmt = connection.prepareStatement(SQL);
            rs    = pstmt.executeQuery();

            while (rs.next()) {
                results.add(mapRowToResident(rs));
            }
            return results;

        } catch (SQLException e) {
            System.err.println("[ResidentDAO] ERROR in getAllResidents(): " + e.getMessage());
            e.printStackTrace();
            return results;

        } finally {
            DatabaseConnection.close(pstmt, rs);
        }
    }
    //return every resident with his status
    public List<Resident> getAllByStatus(String status) {

        final String SQL = "SELECT residentId, name, email, gender, status, enrollmentDate "
                         + "FROM Resident WHERE status = ? ORDER BY name ASC";

        List<Resident>    results = new ArrayList<>();
        PreparedStatement pstmt   = null;
        ResultSet         rs      = null;

        try {
            pstmt = connection.prepareStatement(SQL);
            pstmt.setString(1, status);
            rs = pstmt.executeQuery();

            while (rs.next()) {
                results.add(mapRowToResident(rs));
            }
            return results;

        } catch (SQLException e) {
            System.err.println("[ResidentDAO] ERROR in getAllByStatus(): " + e.getMessage());
            e.printStackTrace();
            return results;

        } finally {
            DatabaseConnection.close(pstmt, rs);
        }
    }
    // Private helpers
     // Duplicate registration check.(UC1)
    private boolean isEmailAlreadyRegistered(String email) {
        final String SQL = "SELECT COUNT(*) FROM Resident WHERE email = ?";
        PreparedStatement pstmt = null;
        ResultSet         rs    = null;
        try {
            pstmt = connection.prepareStatement(SQL);
            pstmt.setString(1, email);
            rs = pstmt.executeQuery();
            if (rs.next()) {
                return rs.getInt(1) > 0;
            }
            return false;

        } catch (SQLException e) {
            System.err.println("[ResidentDAO] ERROR in isEmailAlreadyRegistered(): " + e.getMessage());
            e.printStackTrace();
            return false;

        } finally {
            DatabaseConnection.close(pstmt, rs);
        }
    }
    private Resident mapRowToResident(ResultSet rs) throws SQLException {
        return new Resident(
            rs.getString("residentId"),
            rs.getString("name"),
            rs.getString("email"),
            rs.getString("gender"),
            rs.getString("status"),
            rs.getDate("enrollmentDate").toLocalDate()
        );
    }
    public static class DuplicateEmailException extends Exception {
        public DuplicateEmailException(String message) {
            super(message);
        }
    }
}
