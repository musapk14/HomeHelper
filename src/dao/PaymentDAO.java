package dao;

import db.DatabaseConnection;
import model.Payment;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class PaymentDAO {

    private final Connection connection;

    public PaymentDAO() {
        this.connection = DatabaseConnection.getInstance().getConnection();
    }
    public String recordPayment(Payment payment) {

        if (connection == null) {
            System.err.println("[PaymentDAO] ERROR: Database connection is not available.");
            return null;
        }
        if (payment == null) {
            System.err.println("[PaymentDAO] ERROR: Payment cannot be null.");
            return null;
        }
        if (isBlank(payment.getPaymentId()) || isBlank(payment.getLedgerId())
                || isBlank(payment.getMethod()) || isBlank(payment.getReferenceNumber())
                || payment.getPaymentDate() == null) {
            System.err.println("[PaymentDAO] ERROR: Payment is missing required fields.");
            return null;
        }
        if (payment.getAmount() <= 0) {
            System.err.println("[PaymentDAO] ERROR: Payment amount must be > 0.");
            return null;
        }
        if (isDuplicateReference(payment.getReferenceNumber())) {
            System.err.println("[PaymentDAO] BLOCKED: Duplicate referenceNumber -> "
                             + payment.getReferenceNumber());
            return null;
        }

        final String insertPayment =
            "INSERT INTO Payment "
          + "(paymentId, ledgerId, amount, paymentDate, method, referenceNumber) "
          + "VALUES (?, ?, ?, ?, ?, ?)";

        final String lockLedger =
            "SELECT totalAmount, status FROM FeeLedger WHERE ledgerId = ? FOR UPDATE";

        final String sumPayments =
            "SELECT COALESCE(SUM(amount), 0) AS totalPaid FROM Payment WHERE ledgerId = ?";

        final String updateLedgerStatus =
            "UPDATE FeeLedger SET status = ? WHERE ledgerId = ?";

        PreparedStatement payStmt = null;
        PreparedStatement lockStmt = null;
        PreparedStatement sumStmt = null;
        PreparedStatement statusStmt = null;
        ResultSet ledgerRs = null;
        ResultSet sumRs = null;

        try {
            connection.setAutoCommit(false);

            lockStmt = connection.prepareStatement(lockLedger);
            lockStmt.setString(1, payment.getLedgerId());
            ledgerRs = lockStmt.executeQuery();

            if (!ledgerRs.next()) {
                connection.rollback();
                System.err.println("[PaymentDAO] ERROR: Ledger not found: " + payment.getLedgerId());
                return null;
            }

            String currentStatus = ledgerRs.getString("status");
            BigDecimal totalAmount = normalized(ledgerRs.getBigDecimal("totalAmount"));
            if ("Paid".equalsIgnoreCase(currentStatus)) {
                connection.rollback();
                System.err.println("[PaymentDAO] BLOCKED: Ledger is already settled: " + payment.getLedgerId());
                return null;
            }

            sumStmt = connection.prepareStatement(sumPayments);
            sumStmt.setString(1, payment.getLedgerId());
            sumRs = sumStmt.executeQuery();

            BigDecimal paidBefore = BigDecimal.ZERO;
            if (sumRs.next()) {
                paidBefore = normalized(sumRs.getBigDecimal("totalPaid"));
            }
            BigDecimal balanceBefore = totalAmount.subtract(paidBefore).max(BigDecimal.ZERO);

            if (balanceBefore.compareTo(BigDecimal.ZERO) == 0) {
                connection.rollback();
                System.err.println("[PaymentDAO] BLOCKED: Ledger balance is already zero.");
                return null;
            }

            BigDecimal paymentAmount = normalized(payment.getAmount());
            if (paymentAmount.compareTo(balanceBefore) > 0) {
                System.out.printf("[PaymentDAO] WARNING: Overpayment detected. Balance=%.2f, Payment=%.2f%n",
                    balanceBefore.doubleValue(), payment.getAmount());
            }

            payStmt = connection.prepareStatement(insertPayment);
            payStmt.setString(1, payment.getPaymentId());
            payStmt.setString(2, payment.getLedgerId());
            payStmt.setDouble(3, payment.getAmount());
            payStmt.setDate(4, Date.valueOf(payment.getPaymentDate()));
            payStmt.setString(5, payment.getMethod());
            payStmt.setString(6, payment.getReferenceNumber());
            payStmt.executeUpdate();

            BigDecimal balanceAfter = balanceBefore.subtract(paymentAmount).max(BigDecimal.ZERO);
            statusStmt = connection.prepareStatement(updateLedgerStatus);
            statusStmt.setString(1, balanceAfter.compareTo(BigDecimal.ZERO) == 0 ? "Paid" : "Partial");
            statusStmt.setString(2, payment.getLedgerId());
            statusStmt.executeUpdate();

            connection.commit();

            String receipt = buildReceipt(payment, balanceBefore.doubleValue());
            System.out.println("[PaymentDAO] Payment committed: " + payment.getPaymentId()
                             + " | Ref=" + payment.getReferenceNumber()
                             + " | Amount=" + String.format("%.2f", payment.getAmount()) + " PKR");
            System.out.println(receipt);
            return receipt;
        } catch (SQLException e) {
            try {
                connection.rollback();
            } catch (SQLException ex) {
                ex.printStackTrace();
            }
            System.err.println("[PaymentDAO] ERROR in recordPayment(): " + e.getMessage());
            e.printStackTrace();
            return null;

        } finally {
            try {
                connection.setAutoCommit(true);
            } catch (SQLException e) {
                e.printStackTrace();
            }
            DatabaseConnection.close(lockStmt, ledgerRs);
            DatabaseConnection.close(sumStmt, sumRs);
            DatabaseConnection.close(payStmt);
            DatabaseConnection.close(statusStmt);
        }
    }
     //Returns true if the given referenceNumber already exists.
    public boolean isDuplicateReference(String referenceNumber) {

        final String sql = "SELECT COUNT(*) FROM Payment WHERE referenceNumber = ?";

        PreparedStatement pstmt = null;
        ResultSet rs = null;
        try {
            pstmt = connection.prepareStatement(sql);
            pstmt.setString(1, referenceNumber);
            rs = pstmt.executeQuery();
            if (rs.next()) {
                return rs.getInt(1) > 0;
            }
            return false;

        } catch (SQLException e) {
            System.err.println("[PaymentDAO] ERROR in isDuplicateReference(): " + e.getMessage());
            e.printStackTrace();
            return false;

        } finally {
            DatabaseConnection.close(pstmt, rs);
        }
    }
    public double getLedgerBalance(String ledgerId) {

        final String sql =
            "SELECT fl.totalAmount, COALESCE(SUM(p.amount), 0) AS totalPaid "
          + "FROM FeeLedger fl "
          + "LEFT JOIN Payment p ON fl.ledgerId = p.ledgerId "
          + "WHERE fl.ledgerId = ? "
          + "GROUP BY fl.totalAmount";

        PreparedStatement pstmt = null;
        ResultSet rs = null;

        try {
            pstmt = connection.prepareStatement(sql);
            pstmt.setString(1, ledgerId);
            rs = pstmt.executeQuery();

            if (rs.next()) {
                BigDecimal totalAmount = normalized(rs.getBigDecimal("totalAmount"));
                BigDecimal totalPaid = normalized(rs.getBigDecimal("totalPaid"));
                return totalAmount.subtract(totalPaid).max(BigDecimal.ZERO).doubleValue();
            }
            return -1.0;

        } catch (SQLException e) {
            System.err.println("[PaymentDAO] ERROR in getLedgerBalance(): " + e.getMessage());
            e.printStackTrace();
            return -1.0;

        } finally {
            DatabaseConnection.close(pstmt, rs);
        }
    }
    public List<Payment> getPaymentsByLedger(String ledgerId) {

        final String sql =
            "SELECT paymentId, ledgerId, amount, paymentDate, method, referenceNumber "
          + "FROM Payment "
          + "WHERE ledgerId = ? "
          + "ORDER BY paymentDate ASC";

        List<Payment> results = new ArrayList<>();
        PreparedStatement pstmt = null;
        ResultSet rs = null;

        try {
            pstmt = connection.prepareStatement(sql);
            pstmt.setString(1, ledgerId);
            rs = pstmt.executeQuery();
            while (rs.next()) {
                results.add(mapRow(rs));
            }
            return results;

        } catch (SQLException e) {
            System.err.println("[PaymentDAO] ERROR in getPaymentsByLedger(): " + e.getMessage());
            e.printStackTrace();
            return results;

        } finally {
            DatabaseConnection.close(pstmt, rs);
        }
    }
    public String getLedgerId(String residentId, String billingPeriod) {

        final String sql =
            "SELECT ledgerId FROM FeeLedger "
          + "WHERE residentId = ? AND billingPeriod = ?";

        PreparedStatement pstmt = null;
        ResultSet rs = null;

        try {
            pstmt = connection.prepareStatement(sql);
            pstmt.setString(1, residentId);
            pstmt.setString(2, billingPeriod);
            rs = pstmt.executeQuery();
            if (rs.next()) {
                return rs.getString("ledgerId");
            }
            return null;

        } catch (SQLException e) {
            System.err.println("[PaymentDAO] ERROR in getLedgerId(): " + e.getMessage());
            e.printStackTrace();
            return null;

        } finally {
            DatabaseConnection.close(pstmt, rs);
        }
    }
    public String getLedgerStatus(String ledgerId) {
        final String sql = "SELECT status FROM FeeLedger WHERE ledgerId = ?";
        PreparedStatement pstmt = null;
        ResultSet rs = null;
        try {
            pstmt = connection.prepareStatement(sql);
            pstmt.setString(1, ledgerId);
            rs = pstmt.executeQuery();
            if (rs.next()) {
                return rs.getString("status");
            }
            return null;

        } catch (SQLException e) {
            System.err.println("[PaymentDAO] ERROR in getLedgerStatus(): " + e.getMessage());
            e.printStackTrace();
            return null;

        } finally {
            DatabaseConnection.close(pstmt, rs);
        }
    }

    private Payment mapRow(ResultSet rs) throws SQLException {
        return new Payment(
            rs.getString("paymentId"),
            rs.getString("ledgerId"),
            rs.getDouble("amount"),
            rs.getDate("paymentDate").toLocalDate(),
            rs.getString("method"),
            rs.getString("referenceNumber")
        );
    }

    private BigDecimal normalized(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal normalized(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
    private String buildReceipt(Payment payment, double balanceBefore) {
        double balanceAfter = Math.max(0.0, balanceBefore - payment.getAmount());
        double cashReturned = Math.max(0.0, payment.getAmount() - balanceBefore);
        return String.format(
            "%n  ╔══════════════════════════════════════════╗%n"
          + "  ║           HOMEHELPER - RECEIPT           ║%n"
          + "  ╠══════════════════════════════════════════╣%n"
          + "  ║  Payment ID  : %-26s║%n"
          + "  ║  Ledger ID   : %-26s║%n"
          + "  ║  Date        : %-26s║%n"
          + "  ║  Method      : %-26s║%n"
          + "  ║  Reference # : %-26s║%n"
          + "  ╠══════════════════════════════════════════╣%n"
          + "  ║  Amount Paid : PKR %,-22.2f║%n"
          + "  ║  Balance     : PKR %,-22.2f║%n"
          + "  ║  Cash Back   : PKR %,-22.2f║%n"
          + "  ╚══════════════════════════════════════════╝%n",
            payment.getPaymentId(),
            payment.getLedgerId(),
            payment.getPaymentDate().toString(),
            payment.getMethod(),
            payment.getReferenceNumber(),
            payment.getAmount(),
            balanceAfter,
            cashReturned
        );
    }
}
