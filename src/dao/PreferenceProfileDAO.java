package dao;

import db.DatabaseConnection;
import model.PreferenceProfile;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
public class PreferenceProfileDAO {
    private final Connection connection;
    private boolean personalityColumnChecked;
    private boolean personalityColumnAvailable;
    public PreferenceProfileDAO() {
        this.connection = DatabaseConnection.getInstance().getConnection();
        ensurePersonalityColumn();
    }
    public boolean saveProfile(PreferenceProfile profile) {
        if (profile.getCleanlinessLevel() < 1 || profile.getCleanlinessLevel() > 5) {
            System.err.println("[PreferenceProfileDAO] ERROR: cleanlinessLevel must be 1-5.");
            return false;
        }

        final String sqlWithPersonality =
            "INSERT INTO PreferenceProfile "
          + "(profileId, residentId, sleepSchedule, studyHabits, cleanlinessLevel, "
          + " roomTypePreference, acPreference, foodPreference, personalityType, lastUpdated) "
          + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?) "
          + "ON DUPLICATE KEY UPDATE "
          + "  sleepSchedule      = VALUES(sleepSchedule), "
          + "  studyHabits        = VALUES(studyHabits), "
          + "  cleanlinessLevel   = VALUES(cleanlinessLevel), "
          + "  roomTypePreference = VALUES(roomTypePreference), "
          + "  acPreference       = VALUES(acPreference), "
          + "  foodPreference     = VALUES(foodPreference), "
          + "  personalityType    = VALUES(personalityType), "
          + "  lastUpdated        = VALUES(lastUpdated)";

        final String sqlWithoutPersonality =
            "INSERT INTO PreferenceProfile "
          + "(profileId, residentId, sleepSchedule, studyHabits, cleanlinessLevel, "
          + " roomTypePreference, acPreference, foodPreference, lastUpdated) "
          + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) "
          + "ON DUPLICATE KEY UPDATE "
          + "  sleepSchedule      = VALUES(sleepSchedule), "
          + "  studyHabits        = VALUES(studyHabits), "
          + "  cleanlinessLevel   = VALUES(cleanlinessLevel), "
          + "  roomTypePreference = VALUES(roomTypePreference), "
          + "  acPreference       = VALUES(acPreference), "
          + "  foodPreference     = VALUES(foodPreference), "
          + "  lastUpdated        = VALUES(lastUpdated)";

        PreparedStatement pstmt = null;
        try {
            if (personalityColumnAvailable) {
                pstmt = connection.prepareStatement(sqlWithPersonality);
                pstmt.setString(1, profile.getProfileId());
                pstmt.setString(2, profile.getResidentId());
                pstmt.setString(3, profile.getSleepSchedule());
                pstmt.setString(4, profile.getStudyHabits());
                pstmt.setInt(5, profile.getCleanlinessLevel());
                pstmt.setString(6, profile.getRoomTypePreference());
                pstmt.setBoolean(7, profile.isAcPreference());
                pstmt.setBoolean(8, profile.isFoodPreference());
                pstmt.setString(9, profile.getPersonalityType());
                pstmt.setDate(10, Date.valueOf(LocalDate.now()));
            } else {
                pstmt = connection.prepareStatement(sqlWithoutPersonality);
                pstmt.setString(1, profile.getProfileId());
                pstmt.setString(2, profile.getResidentId());
                pstmt.setString(3, profile.getSleepSchedule());
                pstmt.setString(4, profile.getStudyHabits());
                pstmt.setInt(5, profile.getCleanlinessLevel());
                pstmt.setString(6, profile.getRoomTypePreference());
                pstmt.setBoolean(7, profile.isAcPreference());
                pstmt.setBoolean(8, profile.isFoodPreference());
                pstmt.setDate(9, Date.valueOf(LocalDate.now()));
            }

            int rows = pstmt.executeUpdate();
            if (rows > 0) {
                System.out.println("[PreferenceProfileDAO] Profile saved for resident: " + profile.getResidentId());
                return true;
            }
            return false;

        } catch (SQLException e) {
            System.err.println("[PreferenceProfileDAO] ERROR in saveProfile(): " + e.getMessage());
            e.printStackTrace();
            return false;

        } finally {
            DatabaseConnection.close(pstmt);
        }
    }

    public PreferenceProfile findByResidentId(String residentId) {

        final String sql =
            "SELECT profileId, residentId, sleepSchedule, studyHabits, "
          + "       cleanlinessLevel, roomTypePreference, acPreference, "
          + "       foodPreference, lastUpdated"
          + (personalityColumnAvailable ? ", personalityType " : " ")
          + "FROM PreferenceProfile "
          + "WHERE residentId = ?";

        PreparedStatement pstmt = null;
        ResultSet rs = null;

        try {
            pstmt = connection.prepareStatement(sql);
            pstmt.setString(1, residentId);
            rs = pstmt.executeQuery();
            if (rs.next()) {
                return mapRow(rs);
            }
            return null;

        } catch (SQLException e) {
            System.err.println("[PreferenceProfileDAO] ERROR in findByResidentId(): " + e.getMessage());
            e.printStackTrace();
            return null;

        } finally {
            DatabaseConnection.close(pstmt, rs);
        }
    }

    private PreferenceProfile mapRow(ResultSet rs) throws SQLException {
        return new PreferenceProfile(
            rs.getString("profileId"),
            rs.getString("residentId"),
            rs.getString("sleepSchedule"),
            rs.getString("studyHabits"),
            rs.getInt("cleanlinessLevel"),
            rs.getString("roomTypePreference"),
            rs.getBoolean("acPreference"),
            rs.getBoolean("foodPreference"),
            personalityColumnAvailable ? rs.getString("personalityType") : PreferenceProfile.PERSONALITY_AMBIVERT,
            rs.getDate("lastUpdated").toLocalDate()
        );
    }

    private void ensurePersonalityColumn() {
        if (personalityColumnChecked || connection == null) {
            return;
        }
        personalityColumnChecked = true;

        PreparedStatement checkStmt = null;
        ResultSet rs = null;
        Statement alterStmt = null;

        try {
            checkStmt = connection.prepareStatement(
                "SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS "
              + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'PreferenceProfile' "
              + "AND COLUMN_NAME = 'personalityType'");
            rs = checkStmt.executeQuery();
            if (rs.next() && rs.getInt(1) > 0) {
                personalityColumnAvailable = true;
                return;
            }

            alterStmt = connection.createStatement();
            alterStmt.executeUpdate(
                "ALTER TABLE PreferenceProfile "
              + "ADD COLUMN personalityType VARCHAR(20) NOT NULL DEFAULT 'Ambivert'");
            personalityColumnAvailable = true;
            System.out.println("[PreferenceProfileDAO] Added personalityType column to PreferenceProfile.");

        } catch (SQLException e) {
            personalityColumnAvailable = false;
            System.err.println("[PreferenceProfileDAO] WARNING: Could not ensure personalityType column: " + e.getMessage());
        } finally {
            DatabaseConnection.close(checkStmt, rs);
            DatabaseConnection.close(alterStmt);
        }
    }
}
