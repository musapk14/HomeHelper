package engine;

import dao.AuditLogDAO;
import db.DatabaseConnection;

import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * SimulationEngine – UC-10 Policy Change Simulator
 * it runs the simulations of rent multipliers, AC charged, food charges and calculate thefinal increment or decrement in the rent for each resident and the overall revenue change for the home. It also logs the simulation session in the database and provides a summary of the results.
 */
public class SimulationEngine {
    private static final double BASE_SINGLE = 8000.0;
    private static final double BASE_DOUBLE = 6000.0;
    private static final double BASE_TRIPLE = 4500.0;
    private static final double BASE_AC     = 2000.0;
    private static final double BASE_FOOD   = 3500.0;

    private final Connection  connection;
    private final AuditLogDAO auditLogDAO;

    public SimulationEngine() {
        this.connection  = DatabaseConnection.getInstance().getConnection();
        this.auditLogDAO = new AuditLogDAO();
    }
    // UC-10 — Run Simulation (main entry point)
    public SimResult runSimulation(SimPolicy policy, String performedBy) {

        System.out.println("[SimEngine] Starting simulation — scope: " + policy.scope);

        //  Step 1: Clone live state into memory  
        List<ResidentSnapshot> snapshots = loadLiveState(policy.scope);

        if (snapshots.isEmpty()) {
            System.err.println("[SimEngine] No active residents in scope: " + policy.scope);
            return null;
        }

        System.out.println("[SimEngine] Loaded " + snapshots.size()
                         + " resident(s) in scope.");

        //  Step 2: Run fiscal engine with new policy (in memory) 
        List<ResidentDelta> deltas = new ArrayList<>();
        double totalCurrentFee  = 0.0;
        double totalProjectedFee = 0.0;

        for (ResidentSnapshot snap : snapshots) {

            double currentFee   = calcFee(snap,
                1.0,                       // current multiplier = baseline
                BASE_AC, BASE_FOOD);

            double projectedFee = calcFee(snap,
                policy.rentMultiplier,
                policy.acSurchargeOverride  > 0 ? policy.acSurchargeOverride  : BASE_AC,
                policy.foodSurchargeOverride > 0 ? policy.foodSurchargeOverride : BASE_FOOD);

            double delta = projectedFee - currentFee;

            deltas.add(new ResidentDelta(
                snap.residentId, snap.residentName,
                snap.roomNumber,  snap.roomType,
                currentFee, projectedFee, delta
            ));

            totalCurrentFee   += currentFee;
            totalProjectedFee += projectedFee;
        }
        // Sort descending by impact (biggest change first)
        deltas.sort(Comparator.comparingDouble(d -> -Math.abs(d.delta)));
        //  Step 3: Build result 
        String sessionId = "SIM-" + System.currentTimeMillis();
        SimResult result = new SimResult(
            sessionId, policy, performedBy,
            deltas, totalCurrentFee, totalProjectedFee
        );

        //  Step 4: Persist simulation session (metadata only) 
        persistSimulationSession(sessionId, policy, performedBy, result);

        //  Step 5: Audit log 
        auditLogDAO.log("SIMULATION_RUN", "SimulationSession", sessionId, performedBy,
            String.format("{\"scope\":\"%s\",\"rentMult\":%.2f,"
                        + "\"totalCurrentFee\":%.2f,\"totalProjectedFee\":%.2f,"
                        + "\"delta\":%.2f}",
                policy.scope, policy.rentMultiplier,
                totalCurrentFee, totalProjectedFee,
                totalProjectedFee - totalCurrentFee));

        System.out.println("[SimEngine] Simulation complete: " + sessionId);
        System.out.println(result.getSummary());

        return result;
    }

    
    // In-memory fee calculation — mirrors FeeCalculator logic exactly
    // but uses policy overrides instead of DB-stored constants
    

    private double calcFee(ResidentSnapshot snap,
                            double rentMultiplier,
                            double acSurcharge,
                            double foodSurcharge) {

        double base = switch (snap.roomType.toLowerCase()) {
            case "single" -> BASE_SINGLE;
            case "double" -> BASE_DOUBLE;
            case "triple" -> BASE_TRIPLE;
            default       -> BASE_DOUBLE;
        };

        double total = base * rentMultiplier;
        if (snap.hasAC)   total += acSurcharge;
        if (snap.hasFood) total += foodSurcharge;
        return total;
    }
    private List<ResidentSnapshot> loadLiveState(String scope) {

        StringBuilder sql = new StringBuilder(
            "SELECT r.residentId, r.name, rm.roomNumber, rm.type, "
          + "       rm.hasAC, rm.hasFood, rm.floor "
          + "FROM RoomAllocation ra "
          + "JOIN Resident r  ON ra.residentId = r.residentId "
          + "JOIN Room     rm ON ra.roomId     = rm.roomId "
          + "WHERE ra.status = 'Active' "
        );

        // Apply scope filter
        String scopeLower = scope.toLowerCase().trim();
        List<Object> params = new ArrayList<>();

        if (scopeLower.startsWith("floor ")) {
            try {
                int floor = Integer.parseInt(scopeLower.replace("floor ", "").trim());
                sql.append("AND rm.floor = ? ");
                params.add(floor);
            } catch (NumberFormatException e) {
                System.err.println("[SimEngine] Unrecognised floor scope: " + scope
                                 + " — defaulting to All Residents.");
            }
        } else if (scopeLower.startsWith("type:")) {
            String type = scope.substring(5).trim(); // e.g. "Single"
            sql.append("AND rm.type = ? ");
            params.add(type);
        }
        // else "All Residents"  no extra filter
        sql.append("ORDER BY r.name ASC");
        List<ResidentSnapshot> snapshots = new ArrayList<>();
        PreparedStatement      pstmt     = null;
        ResultSet              rs        = null;

        try {
            pstmt = connection.prepareStatement(sql.toString());
            for (int i = 0; i < params.size(); i++) {
                if (params.get(i) instanceof Integer) {
                    pstmt.setInt(i + 1, (Integer) params.get(i));
                } else {
                    pstmt.setString(i + 1, (String) params.get(i));
                }
            }
            rs = pstmt.executeQuery();

            while (rs.next()) {
                ResidentSnapshot snap = new ResidentSnapshot();
                snap.residentId   = rs.getString ("residentId");
                snap.residentName = rs.getString ("name");
                snap.roomNumber   = rs.getString ("roomNumber");
                snap.roomType     = rs.getString ("type");
                snap.hasAC        = rs.getBoolean("hasAC");
                snap.hasFood      = rs.getBoolean("hasFood");
                snap.floor        = rs.getInt    ("floor");
                snapshots.add(snap);
            }

        } catch (SQLException e) {
            System.err.println("[SimEngine] ERROR in loadLiveState(): " + e.getMessage());
            e.printStackTrace();

        } finally {
            DatabaseConnection.close(pstmt, rs);
        }
        return snapshots;
    }
    // Persist simulation session (metadata only — no live data touched)
    private void persistSimulationSession(String sessionId, SimPolicy policy,
                                           String performedBy, SimResult result) {

        final String SQL =
            "INSERT INTO SimulationSession "
          + "(sessionId, createdBy, createdAt, parameters, scope, resultSummary, status) "
          + "VALUES (?, ?, ?, ?, ?, ?, 'Completed')";

        String parameters = String.format(
            "{\"rentMultiplier\":%.4f,\"acSurcharge\":%.2f,\"foodSurcharge\":%.2f}",
            policy.rentMultiplier,
            policy.acSurchargeOverride,
            policy.foodSurchargeOverride);

        String resultSummary = String.format(
            "{\"residents\":%d,\"totalCurrent\":%.2f,"
          + "\"totalProjected\":%.2f,\"totalDelta\":%.2f}",
            result.deltas.size(),
            result.totalCurrentFee,
            result.totalProjectedFee,
            result.totalProjectedFee - result.totalCurrentFee);

        PreparedStatement pstmt = null;

        try {
            pstmt = connection.prepareStatement(SQL);
            pstmt.setString   (1, sessionId);
            pstmt.setString   (2, performedBy);
            pstmt.setTimestamp(3, Timestamp.valueOf(LocalDateTime.now()));
            pstmt.setString   (4, parameters);
            pstmt.setString   (5, policy.scope);
            pstmt.setString   (6, resultSummary);
            pstmt.executeUpdate();

            System.out.println("[SimEngine] Session persisted: " + sessionId);

        } catch (SQLException e) {
            System.err.println("[SimEngine] WARNING: Could not persist simulation session: "
                             + e.getMessage());
        } finally {
            DatabaseConnection.close(pstmt);
        }
    }
    public static class SimPolicy {
        /** Multiplier applied to base rent. 1.10 = 10% increase. Default = 1.0 (no change). */
        public double rentMultiplier = 1.0;
        /** Override AC surcharge (PKR). 0 = keep current (2000 PKR). */
        public double acSurchargeOverride = 0.0;
        /** Override food surcharge (PKR). 0 = keep current (3500 PKR). */
        public double foodSurchargeOverride = 0.0;
        public String scope = "All Residents";

        @Override
        public String toString() {
            return String.format("SimPolicy{scope='%s', rentMult=%.2f, AC=%.2f, Food=%.2f}",
                scope, rentMultiplier, acSurchargeOverride, foodSurchargeOverride);
        }
    }
    public static class SimResult {

        public final String          sessionId;
        public final SimPolicy       policy;
        public final String          performedBy;
        public final List<ResidentDelta> deltas;
        public final double          totalCurrentFee;
        public final double          totalProjectedFee;
        public final double          totalDelta;
        public final LocalDateTime   runAt;

        SimResult(String sessionId, SimPolicy policy, String performedBy,
                  List<ResidentDelta> deltas,
                  double totalCurrentFee, double totalProjectedFee) {
            this.sessionId         = sessionId;
            this.policy            = policy;
            this.performedBy       = performedBy;
            this.deltas            = Collections.unmodifiableList(deltas);
            this.totalCurrentFee   = totalCurrentFee;
            this.totalProjectedFee = totalProjectedFee;
            this.totalDelta        = totalProjectedFee - totalCurrentFee;
            this.runAt             = LocalDateTime.now();
        }
        public String getSummary() {

            DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm");
            StringBuilder sb = new StringBuilder();

            sb.append("\n  ╔══════════════════════════════════════════════════════════╗\n");
            sb.append("  ║           HOMEHELPER – POLICY SIMULATION RESULT          ║\n");
            sb.append("  ╠══════════════════════════════════════════════════════════╣\n");
            sb.append(String.format("  ║  Session ID   : %-42s║%n", sessionId));
            sb.append(String.format("  ║  Run By       : %-42s║%n", performedBy));
            sb.append(String.format("  ║  Run At       : %-42s║%n", runAt.format(fmt)));
            sb.append(String.format("  ║  Scope        : %-42s║%n", policy.scope));
            sb.append(String.format("  ║  Rent Mult.   : %-42s║%n",
                String.format("×%.2f  (%+.0f%% change)",
                    policy.rentMultiplier, (policy.rentMultiplier - 1.0) * 100)));
            if (policy.acSurchargeOverride > 0) {
                sb.append(String.format("  ║  AC Surcharge : PKR %-38s║%n",
                    String.format("%,.2f  (was %,.2f)", policy.acSurchargeOverride, BASE_AC)));
            }
            if (policy.foodSurchargeOverride > 0) {
                sb.append(String.format("  ║  Food Surcharge: PKR %-37s║%n",
                    String.format("%,.2f  (was %,.2f)", policy.foodSurchargeOverride, BASE_FOOD)));
            }
            sb.append("  ╠══════════════════════════════════════════════════════════╣\n");
            sb.append(String.format("  ║  Residents In Scope  : %-34s║%n", deltas.size()));
            sb.append(String.format("  ║  Current Monthly Fee : PKR %,-31.2f║%n", totalCurrentFee));
            sb.append(String.format("  ║  Projected Monthly   : PKR %,-31.2f║%n", totalProjectedFee));
            sb.append(String.format("  ║  Total Impact (Δ)    : PKR %,-31.2f║%n", totalDelta));
            sb.append("  ╠══════════════════════════════════════════════════════════╣\n");
            sb.append("  ║  PER-RESIDENT BREAKDOWN (sorted by impact)               ║\n");
            sb.append("  ╠══════════════════════════════════════════════════════════╣\n");

            for (ResidentDelta d : deltas) {
                sb.append(String.format(
                    "  ║  %-8s %-16s Rm%-4s %-6s "
                  + "Curr:%,7.0f  Proj:%,7.0f  Δ:%+,7.0f  ║%n",
                    d.residentId,
                    abbreviate(d.residentName, 16),
                    d.roomNumber,
                    d.roomType,
                    d.currentFee,
                    d.projectedFee,
                    d.delta));
            }

            sb.append("  ╚══════════════════════════════════════════════════════════╝\n");
            sb.append("  NOTE: No live data was modified. This is a sandbox projection.\n");
            return sb.toString();
        }

        /** Returns only the delta rows — useful for JavaFX TableView binding. */
        public List<ResidentDelta> getDeltas() { return deltas; }

        private String abbreviate(String s, int max) {
            if (s == null) return "";
            return s.length() <= max ? s : s.substring(0, max - 1) + "…";
        }
    }
    public static class ResidentDelta {
        public final String residentId;
        public final String residentName;
        public final String roomNumber;
        public final String roomType;
        public final double currentFee;
        public final double projectedFee;
        public final double delta;

        ResidentDelta(String residentId, String residentName,
                      String roomNumber, String roomType,
                      double currentFee, double projectedFee, double delta) {
            this.residentId   = residentId;
            this.residentName = residentName;
            this.roomNumber   = roomNumber;
            this.roomType     = roomType;
            this.currentFee   = currentFee;
            this.projectedFee = projectedFee;
            this.delta        = delta;
        }
    }
    // Private snapshot — used only within simulation run
    private static class ResidentSnapshot {
        String  residentId, residentName, roomNumber, roomType;
        boolean hasAC, hasFood;
        int     floor;
    }
}
