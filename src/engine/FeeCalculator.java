package engine;

import dao.RoomAllocationDAO;
import db.DatabaseConnection;
import model.Room;
import java.sql.*;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
 // FeeCalculator  UC-04 Fiscal Engine genrates the ledger room rent, ac surcharge, food etc
public class FeeCalculator {
    // Fee policy  adjust here without touching logic
    private static final double BASE_RENT_SINGLE = 8000.0;
    private static final double BASE_RENT_DOUBLE = 6000.0;
    private static final double BASE_RENT_TRIPLE = 4500.0;
    private static final double SURCHARGE_AC     = 2000.0;
    private static final double SURCHARGE_FOOD   = 3500.0;

    private final Connection connection;

    public FeeCalculator() {
        this.connection = DatabaseConnection.getInstance().getConnection();
    }
    // UC-04  Generate Ledger (main entry point)
    public boolean generateLedger(String residentId, String billingPeriod) {

    if (connection == null) {
        System.err.println("[FeeCalc] ERROR: Database connection is not available.");
        return false;
    }

    if (residentId == null || residentId.isBlank()) {
        System.err.println("[FeeCalc] ERROR: residentId is blank  ledger skipped.");
        return false;
    }

    //  GUARD 1 Null billingPeriod  NPE prevention (EDGE-C1) 
    if (billingPeriod == null || billingPeriod.isBlank()) {
        System.err.println("[FeeCalc] ERROR: billingPeriod is blank  ledger skipped.");
        return false;
    }

    //  GUARD 2: Only generate ledgers for Verified residents (EDGE-G2) 
    final String STATUS_SQL =
        "SELECT status FROM Resident WHERE residentId = ?";
    PreparedStatement statusStmt = null;
    ResultSet         statusRs   = null;
    try {
        statusStmt = connection.prepareStatement(STATUS_SQL);
        statusStmt.setString(1, residentId);
        statusRs = statusStmt.executeQuery();
        if (statusRs.next()) {
            String resStatus = statusRs.getString("status");
            if (!"Verified".equalsIgnoreCase(resStatus)) {
                System.err.println("[FeeCalc] BLOCKED: Resident " + residentId
                    + " has status '" + resStatus
                    + "'  ledger not generated for non-Verified residents.");
                return false;
            }
        } else {
            System.err.println("[FeeCalc] BLOCKED: Resident not found: " + residentId);
            return false;
        }
    } catch (SQLException e) {
        System.err.println("[FeeCalc] ERROR in resident status check: " + e.getMessage());
        return false;
    } finally {
        DatabaseConnection.close(statusStmt, statusRs);
    }
    //END GUARDS
    //  Step 1: Fetch active room allocation 
    AllocationInfo info = getActiveAllocation(residentId);
    if (info == null) {
        System.err.println("[FeeCalc] No active allocation for resident: " + residentId
                         + "  ledger skipped.");
        return false;
    }
    //  Step 2: Calculate proration ratio 
    double prorationRatio = computeProrationRatio(info.startDate, billingPeriod);
    System.out.printf("[FeeCalc] Proration ratio for %s in %s: %.4f%n",
                      residentId, billingPeriod, prorationRatio);

    //  Step 3: Build line items 
    List<LineItemDraft> lineItems = new ArrayList<>();

    double baseRent = info.basePrice > 0 ? info.basePrice : getBaseRent(info.roomType);
    lineItems.add(new LineItemDraft(
        "Base Rent (" + info.roomType + ")",
        baseRent * prorationRatio
    ));

    if (info.hasAC) {
        lineItems.add(new LineItemDraft(
            "AC Surcharge",
            info.acSurcharge * prorationRatio
        ));
    }

    if (info.hasFood) {
        lineItems.add(new LineItemDraft(
            "Food Surcharge",
            info.foodSurcharge * prorationRatio
        ));
    }

    double totalAmount = lineItems.stream()
                                  .mapToDouble(li -> li.amount)
                                  .sum();

    //  Step 4: Persist ledger + line items in one transaction 
    return persistLedger(residentId, billingPeriod, totalAmount, lineItems);
    }
    public int generateLedgerForAllResidents(String billingPeriod) {

        final String SQL =
            "SELECT DISTINCT ra.residentId "
          + "FROM RoomAllocation ra "
          + "WHERE ra.status = 'Active'";

        List<String>      residentIds = new ArrayList<>();
        PreparedStatement pstmt       = null;
        ResultSet         rs          = null;

        try {
            pstmt = connection.prepareStatement(SQL);
            rs    = pstmt.executeQuery();
            while (rs.next()) residentIds.add(rs.getString("residentId"));

        } catch (SQLException e) {
            System.err.println("[FeeCalc] ERROR fetching active residents: " + e.getMessage());
            return 0;
        } finally {
            DatabaseConnection.close(pstmt, rs);
        }

        int successCount = 0;
        for (String id : residentIds) {
            if (generateLedger(id, billingPeriod)) successCount++;
        }

        System.out.println("[FeeCalc] Batch complete: "
                         + successCount + "/" + residentIds.size()
                         + " ledgers generated for " + billingPeriod);
        return successCount;
    }
    // Proration logic
    /**
     * If the resident moved in during the billing month, charges only for
     * the days they were actually resident. Full month = ratio of 1.0.
     */
    private double computeProrationRatio(LocalDate startDate, String billingPeriod) {

        YearMonth billingMonth = parseBillingPeriod(billingPeriod);
        if (billingMonth == null) return 1.0;

        LocalDate periodStart = billingMonth.atDay(1);
        LocalDate periodEnd   = billingMonth.atEndOfMonth();
        int       daysInMonth = billingMonth.lengthOfMonth();

        // If move-in is before or on the 1st  full month charge
        if (!startDate.isAfter(periodStart)) return 1.0;

        // If move-in is after the billing period ends  shouldn't happen, but guard it
        if (startDate.isAfter(periodEnd)) return 0.0;

        // Partial month: count days from move-in to end of month (inclusive)
        long daysOccupied = ChronoUnit.DAYS.between(startDate, periodEnd) + 1;
        return (double) daysOccupied / daysInMonth;
    }

    /**
     * Parses "Apr-2026" into a YearMonth object.
     */
    private YearMonth parseBillingPeriod(String billingPeriod) {
    if (billingPeriod == null || billingPeriod.isBlank()) return null;

    // Grab the last "MMM-YYYY" pattern  ignores any leading prefixes like "T_"
    java.util.regex.Matcher m =
        java.util.regex.Pattern.compile("([A-Za-z]{3})[\\-](\\d{4})$")
                               .matcher(billingPeriod.trim());

    if (!m.find()) {
        System.err.println("[FeeCalc] Invalid billingPeriod: '" + billingPeriod
            + "'  expected 'MMM-YYYY' e.g. 'May-2026'");
        return null;
    }

    try {
        return YearMonth.of(Integer.parseInt(m.group(2)), monthNameToNumber(m.group(1)));
    } catch (Exception e) {
        System.err.println("[FeeCalc] Could not parse '" + billingPeriod + "': " + e.getMessage());
        return null;
    }
}
    private int monthNameToNumber(String monthAbbr) {
        switch (monthAbbr.toLowerCase()) {
            case "jan": return 1;  case "feb": return 2;  case "mar": return 3;
            case "apr": return 4;  case "may": return 5;  case "jun": return 6;
            case "jul": return 7;  case "aug": return 8;  case "sep": return 9;
            case "oct": return 10; case "nov": return 11; case "dec": return 12;
            default: throw new IllegalArgumentException("Unknown month: " + monthAbbr);
        }
    }
    // DB persistence  transactional
    private boolean persistLedger(String residentId, String billingPeriod,
                                   double totalAmount, List<LineItemDraft> lineItems) {

        final String INSERT_LEDGER =
            "INSERT INTO FeeLedger "
          + "(ledgerId, residentId, billingPeriod, generatedDate, totalAmount, status) "
          + "VALUES (?, ?, ?, ?, ?, 'Unpaid')";

        final String INSERT_LINE_ITEM =
            "INSERT INTO FeeLineItem "
          + "(lineItemId, ledgerId, description, amount, createdDate) "
          + "VALUES (?, ?, ?, ?, ?)";

        String ledgerId = generateId("LDG", residentId, billingPeriod);

        PreparedStatement ledgerStmt   = null;
        PreparedStatement lineItemStmt = null;

        try {
            connection.setAutoCommit(false); // BEGIN TRANSACTION
            ledgerStmt = connection.prepareStatement(INSERT_LEDGER);
            ledgerStmt.setString(1, ledgerId);
            ledgerStmt.setString(2, residentId);
            ledgerStmt.setString(3, billingPeriod);
            ledgerStmt.setDate  (4, Date.valueOf(LocalDate.now()));
            ledgerStmt.setDouble(5, totalAmount);
            ledgerStmt.executeUpdate();
            // Insert each line item
            lineItemStmt = connection.prepareStatement(INSERT_LINE_ITEM);
            int lineNum = 1;
            for (LineItemDraft li : lineItems) {
                String lineItemId = ledgerId + "-LI" + lineNum++;
                lineItemStmt.setString(1, lineItemId);
                lineItemStmt.setString(2, ledgerId);
                lineItemStmt.setString(3, li.description);
                lineItemStmt.setDouble(4, li.amount);
                lineItemStmt.setDate  (5, Date.valueOf(LocalDate.now()));
                lineItemStmt.addBatch();
            }
            lineItemStmt.executeBatch();

            connection.commit(); // COMMIT

            System.out.printf("[FeeCalc] Ledger committed: %s | %s | %s | Total=%.2f PKR%n",
                              ledgerId, residentId, billingPeriod, totalAmount);

            // Print itemised summary to console
            for (LineItemDraft li : lineItems) {
                System.out.printf("          %-30s  %,.2f PKR%n", li.description, li.amount);
            }
            System.out.printf("          %-30s  %,.2f PKR%n", " TOTAL ", totalAmount);

            return true;

        } catch (SQLException e) {
            try { connection.rollback(); } catch (SQLException ex) { ex.printStackTrace(); }
            System.err.println("[FeeCalc] ERROR in persistLedger(): " + e.getMessage());
            e.printStackTrace();
            return false;

        } finally {
            try { connection.setAutoCommit(true); } catch (SQLException e) { e.printStackTrace(); }
            DatabaseConnection.close(ledgerStmt);
            DatabaseConnection.close(lineItemStmt);
        }
    }
    // Private helpers
    private double getBaseRent(String roomType) {
        switch (roomType.toLowerCase()) {
            case "single": return BASE_RENT_SINGLE;
            case "double": return BASE_RENT_DOUBLE;
            case "triple": return BASE_RENT_TRIPLE;
            default:
                System.err.println("[FeeCalc] Unknown room type: " + roomType
                                 + "  using Double rate.");
                return BASE_RENT_DOUBLE;
        }
    }

    /**
     * Fetches the active allocation details (room type, AC, food, start date)
     * for the given resident. Returns null if no active allocation exists.
     */
    private AllocationInfo getActiveAllocation(String residentId) {

        final String SQL =
            "SELECT ra.startDate, rm.type, rm.hasAC, rm.hasFood, "
          + "       COALESCE(rm.basePrice, 0) AS basePrice, "
          + "       COALESCE(rm.acSurcharge, ?) AS acSurcharge, "
          + "       COALESCE(rm.foodSurcharge, ?) AS foodSurcharge "
          + "FROM RoomAllocation ra "
          + "JOIN Room rm ON ra.roomId = rm.roomId "
          + "WHERE ra.residentId = ? AND ra.status = 'Active' "
          + "LIMIT 1";

        PreparedStatement pstmt = null;
        ResultSet         rs    = null;

        try {
            pstmt = connection.prepareStatement(SQL);
            pstmt.setDouble(1, SURCHARGE_AC);
            pstmt.setDouble(2, SURCHARGE_FOOD);
            pstmt.setString(3, residentId);
            rs = pstmt.executeQuery();

            if (rs.next()) {
                AllocationInfo info = new AllocationInfo();
                info.startDate = rs.getDate("startDate").toLocalDate();
                info.roomType  = rs.getString("type");
                info.hasAC     = rs.getBoolean("hasAC");
                info.hasFood   = rs.getBoolean("hasFood");
                info.basePrice = rs.getDouble("basePrice");
                info.acSurcharge = rs.getDouble("acSurcharge");
                info.foodSurcharge = rs.getDouble("foodSurcharge");
                return info;
            }
            return null;

        } catch (SQLException e) {
            System.err.println("[FeeCalc] ERROR in getActiveAllocation(): " + e.getMessage());
            e.printStackTrace();
            return null;

        } finally {
            DatabaseConnection.close(pstmt, rs);
        }
    }
    /** Generates a readable, collision-resistant ledger ID */
    private String generateId(String prefix, String residentId, String billingPeriod) {
        return prefix + "-" + residentId + "-" + billingPeriod.replace("-", "");
    }
    // Inner data holders  private, no getters needed
    private static class AllocationInfo {
        LocalDate startDate;
        String    roomType;
        boolean   hasAC;
        boolean   hasFood;
        double    basePrice;
        double    acSurcharge = SURCHARGE_AC;
        double    foodSurcharge = SURCHARGE_FOOD;
    }

    private static class LineItemDraft {
        String description;
        double amount;

        LineItemDraft(String description, double amount) {
            this.description = description;
            this.amount      = amount;
        }
    }
}
