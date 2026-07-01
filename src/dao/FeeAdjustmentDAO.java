package dao;

import db.DatabaseConnection;
import model.FeeAdjustment;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
public class FeeAdjustmentDAO {

    private final Connection connection;
    // Penalty cap — UC-05 extension: "Penalty capped at limit"
    private static final double MAX_PENALTY_AMOUNT = 5000.0; // PKR

    public FeeAdjustmentDAO() {
        this.connection = DatabaseConnection.getInstance().getConnection();
    }
    public boolean applyAdjustment(FeeAdjustment adjustment) {

        //  Guard 1: Validate adjustment type 
        String type = adjustment.getAdjustmentType();
        if (!type.equals("Discount") && !type.equals("Penalty") && !type.equals("Scholarship")) {
            System.err.println("[FeeAdjustmentDAO] ERROR: Invalid adjustmentType: " + type
                             + " — must be 'Discount', 'Penalty', or 'Scholarship'.");
            return false;
        }
        //  Guard 2: Penalty cap (UC-05 Extension) 
        if (type.equals("Penalty") && adjustment.getAmount() > MAX_PENALTY_AMOUNT) {
            System.err.printf("[FeeAdjustmentDAO] BLOCKED: Penalty %.2f exceeds cap of %.2f PKR.%n",
                              adjustment.getAmount(), MAX_PENALTY_AMOUNT);
            return false;
        }
        //  Guard 3: Discount/Scholarship must be negative amount 
        if ((type.equals("Discount") || type.equals("Scholarship"))
                && adjustment.getAmount() > 0) {
            // Auto-negate to enforce convention: discounts are always negative
            System.out.println("[FeeAdjustmentDAO] INFO: Negating amount for "
                             + type + " — discounts must reduce the total.");
            adjustment.setAmount(-Math.abs(adjustment.getAmount()));
        }
        String ledgerStatus = getLedgerStatus(adjustment.getLedgerId());
        if (ledgerStatus == null) {
            System.err.println("[FeeAdjustmentDAO] ERROR: Ledger not found: "
                             + adjustment.getLedgerId());
            return false;
        }
        if (ledgerStatus.equals("Paid")) {
            System.err.println("[FeeAdjustmentDAO] BLOCKED: Cannot adjust a 'Paid' ledger — "
                             + adjustment.getLedgerId());
            return false;
        }
        final String INSERT_ADJUSTMENT =
            "INSERT INTO FeeAdjustment "
          + "(adjustmentId, ledgerId, adjustmentType, reason, amount, appliedDate, appliedBy) "
          + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        final String UPDATE_LEDGER_TOTAL =
            "UPDATE FeeLedger fl "
          + "SET fl.totalAmount = ("
          + "    SELECT COALESCE(SUM(li.amount), 0) "
          + "    FROM FeeLineItem li WHERE li.ledgerId = fl.ledgerId"
          + ") + ("
          + "    SELECT COALESCE(SUM(fa.amount), 0) "
          + "    FROM FeeAdjustment fa WHERE fa.ledgerId = fl.ledgerId"
          + ") "
          + "WHERE fl.ledgerId = ?";

        PreparedStatement adjStmt    = null;
        PreparedStatement totalStmt  = null;

        try {
            connection.setAutoCommit(false); // BEGIN TRANSACTION
            adjStmt = connection.prepareStatement(INSERT_ADJUSTMENT);
            adjStmt.setString(1, adjustment.getAdjustmentId());
            adjStmt.setString(2, adjustment.getLedgerId());
            adjStmt.setString(3, adjustment.getAdjustmentType());
            adjStmt.setString(4, adjustment.getReason());
            adjStmt.setDouble(5, adjustment.getAmount());
            adjStmt.setDate  (6, Date.valueOf(adjustment.getAppliedDate()));
            adjStmt.setString(7, adjustment.getAppliedBy());
            adjStmt.executeUpdate();
            // Step 2 — Recompute ledger totalAmount
            totalStmt = connection.prepareStatement(UPDATE_LEDGER_TOTAL);
            totalStmt.setString(1, adjustment.getLedgerId());
            totalStmt.executeUpdate();

            connection.commit();

            System.out.printf("[FeeAdjustmentDAO] Adjustment committed: %s | %s | "
                            + "Type=%-12s | Amount=%+.2f PKR | Reason=%s%n",
                    adjustment.getAdjustmentId(),
                    adjustment.getLedgerId(),
                    adjustment.getAdjustmentType(),
                    adjustment.getAmount(),
                    adjustment.getReason());
            return true;

        } catch (SQLException e) {
            try { connection.rollback(); } catch (SQLException ex) { ex.printStackTrace(); }
            System.err.println("[FeeAdjustmentDAO] ERROR in applyAdjustment(): " + e.getMessage());
            e.printStackTrace();
            return false;

        } finally {
            try { connection.setAutoCommit(true); } catch (SQLException e) { e.printStackTrace(); }
            DatabaseConnection.close(adjStmt);
            DatabaseConnection.close(totalStmt);
        }
    }
    // Lookup helpers
    public List<FeeAdjustment> getAdjustmentsByLedger(String ledgerId) {

        final String SQL =
            "SELECT adjustmentId, ledgerId, adjustmentType, reason, "
          + "       amount, appliedDate, appliedBy "
          + "FROM FeeAdjustment "
          + "WHERE ledgerId = ? "
          + "ORDER BY appliedDate ASC";

        List<FeeAdjustment> results = new ArrayList<>();
        PreparedStatement   pstmt   = null;
        ResultSet           rs      = null;

        try {
            pstmt = connection.prepareStatement(SQL);
            pstmt.setString(1, ledgerId);
            rs = pstmt.executeQuery();
            while (rs.next()) results.add(mapRow(rs));
            return results;

        } catch (SQLException e) {
            System.err.println("[FeeAdjustmentDAO] ERROR in getAdjustmentsByLedger(): "
                             + e.getMessage());
            e.printStackTrace();
            return results;

        } finally {
            DatabaseConnection.close(pstmt, rs);
        }
    }

    /**
     * Returns the updated totalAmount for a ledger after all adjustments.
     * Useful for UI display and receipt generation.
     *
     * @param ledgerId  Target ledger
     * @return          Current totalAmount, or -1.0 on error
     */
    public double getAdjustedTotal(String ledgerId) {

        final String SQL =
            "SELECT totalAmount FROM FeeLedger WHERE ledgerId = ?";

        PreparedStatement pstmt = null;
        ResultSet         rs    = null;

        try {
            pstmt = connection.prepareStatement(SQL);
            pstmt.setString(1, ledgerId);
            rs = pstmt.executeQuery();
            if (rs.next()) return rs.getDouble("totalAmount");
            return -1.0;

        } catch (SQLException e) {
            System.err.println("[FeeAdjustmentDAO] ERROR in getAdjustedTotal(): " + e.getMessage());
            e.printStackTrace();
            return -1.0;

        } finally {
            DatabaseConnection.close(pstmt, rs);
        }
    }

   
    // Private helpers
    private String getLedgerStatus(String ledgerId) {

        final String SQL = "SELECT status FROM FeeLedger WHERE ledgerId = ?";

        PreparedStatement pstmt = null;
        ResultSet         rs    = null;

        try {
            pstmt = connection.prepareStatement(SQL);
            pstmt.setString(1, ledgerId);
            rs = pstmt.executeQuery();
            if (rs.next()) return rs.getString("status");
            return null;

        } catch (SQLException e) {
            System.err.println("[FeeAdjustmentDAO] ERROR in getLedgerStatus(): " + e.getMessage());
            e.printStackTrace();
            return null;

        } finally {
            DatabaseConnection.close(pstmt, rs);
        }
    }
    private FeeAdjustment mapRow(ResultSet rs) throws SQLException {
        return new FeeAdjustment(
            rs.getString("adjustmentId"),
            rs.getString("ledgerId"),
            rs.getString("adjustmentType"),
            rs.getString("reason"),
            rs.getDouble("amount"),
            rs.getDate  ("appliedDate").toLocalDate(),
            rs.getString("appliedBy")
        );
    }
}
