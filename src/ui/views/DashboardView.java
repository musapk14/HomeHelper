package ui.views;

import dao.*;
import db.DatabaseConnection;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import model.*;
import ui.UIHelper;

import java.sql.*;
import java.util.List;

/**
 * DashboardView – Overview of key system statistics.
 * UC-11 equivalent: live counts + recent audit activity.
 */
public class DashboardView {

    private final VBox root = new VBox(24);

    public DashboardView() {
        root.setStyle("-fx-background-color: transparent;");
        build();
    }

    private void build() {
        UIHelper.playEntranceAnimation(root);
        root.getChildren().addAll(
            UIHelper.pageHeader("Dashboard", "Live overview of the hostel system"),
            buildStatCards(),
            buildBottomRow()
        );
    }

    // ── Stat cards row ────────────────────────────────────────────
    private FlowPane buildStatCards() {
        FlowPane row = new FlowPane();
        row.setHgap(16);
        row.setVgap(16);
        row.setAlignment(Pos.CENTER_LEFT);

        int totalResidents = 0, verified = 0, pending = 0;
        int totalRooms = 0, availRooms = 0;
        int allocations = 0;
        double outstanding = 0;

        try {
            ResidentDAO rDAO = new ResidentDAO();
            List<Resident> all = rDAO.getAllResidents();
            totalResidents = all.size();
            verified = (int) all.stream().filter(r -> "Verified".equals(r.getStatus())).count();
            pending  = (int) all.stream().filter(r -> "Pending".equals(r.getStatus())).count();

            RoomDAO roomDAO = new RoomDAO();
            totalRooms = roomDAO.getAllRooms().size();
            availRooms = roomDAO.getAvailableRooms().size();

            // Count active allocations via DB
            Connection conn = DatabaseConnection.getInstance().getConnection();
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT COUNT(*) FROM RoomAllocation WHERE status='Active'");
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) allocations = rs.getInt(1);
            }
            // Outstanding balance
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT COALESCE(SUM(totalAmount),0) FROM FeeLedger WHERE status!='Paid'");
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) outstanding = rs.getDouble(1);
            }
        } catch (Exception e) {
            // DB not connected — show zeroes
        }

        VBox c1 = statCard("👤", String.valueOf(totalResidents), "Total Residents", "#818cf8");
        VBox c2 = statCard("✅", String.valueOf(verified),       "Verified",         "#34d399");
        VBox c3 = statCard("⏳", String.valueOf(pending),        "Pending Review",   "#fbbf24");
        VBox c4 = statCard("🚪", String.valueOf(availRooms) + "/" + totalRooms, "Rooms Available", "#818cf8");
        VBox c5 = statCard("🔗", String.valueOf(allocations),    "Active Allocations","#34d399");
        VBox c6 = statCard("💰", String.format("%.0f", outstanding), "PKR Outstanding", "#f87171");
        UIHelper.animateStatCards(c1, c2, c3, c4, c5, c6);

        row.getChildren().addAll(c1, c2, c3, c4, c5, c6);
        return row;
    }

    private VBox statCard(String icon, String value, String label, String color) {
        VBox card = new VBox(10);
        card.getStyleClass().add("stat-card");

        HBox top = new HBox();
        top.setAlignment(Pos.CENTER_LEFT);
        Label iconLbl = new Label(icon);
        iconLbl.setStyle("-fx-font-size: 20px;");
        top.getChildren().add(iconLbl);

        Label val = new Label(value);
        val.setStyle("-fx-font-size: 26px; -fx-font-weight: bold; -fx-text-fill: " + color + ";");

        Label lbl = new Label(label);
        lbl.getStyleClass().add("stat-label");

        card.getChildren().addAll(top, val, lbl);
        return card;
    }

    // ── Bottom row: recent audit + room occupancy ─────────────────
    private HBox buildBottomRow() {
        HBox row = new HBox(20);

        // Recent Audit Log
        VBox auditCard = UIHelper.card();
        HBox.setHgrow(auditCard, Priority.ALWAYS);
        Label auditTitle = new Label("Recent Activity");
        auditTitle.getStyleClass().add("text-subheading");

        VBox auditList = new VBox(6);
        try {
            Connection conn = DatabaseConnection.getInstance().getConnection();
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT eventType, entityType, entityId, eventTimestamp " +
                    "FROM AuditLog ORDER BY eventTimestamp DESC LIMIT 8");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    HBox entry = new HBox(10);
                    entry.setAlignment(Pos.CENTER_LEFT);
                    Label type = new Label("●");
                    type.setStyle("-fx-text-fill: #5b6ef8;");
                    Label text = new Label(rs.getString("eventType") + " → " +
                                           rs.getString("entityType") + " " +
                                           rs.getString("entityId"));
                    text.getStyleClass().add("text-body");
                    Label ts = new Label(rs.getString("eventTimestamp"));
                    ts.getStyleClass().add("text-secondary");
                    Region sp = UIHelper.spacer();
                    entry.getChildren().addAll(type, text, sp, ts);
                    auditList.getChildren().add(entry);
                }
            }
        } catch (Exception e) {
            auditList.getChildren().add(new Label("No activity yet.") {{
                getStyleClass().add("text-secondary");
            }});
        }
        if (auditList.getChildren().isEmpty()) {
            Label noData = new Label("No recent activity.");
            noData.getStyleClass().add("text-secondary");
            auditList.getChildren().add(noData);
        }

        auditCard.getChildren().addAll(auditTitle, auditList);

        // Room status breakdown
        VBox roomCard = UIHelper.card();
        roomCard.setPrefWidth(280);
        Label roomTitle = new Label("Room Status");
        roomTitle.getStyleClass().add("text-subheading");

        VBox roomList = new VBox(10);
        try {
            Connection conn = DatabaseConnection.getInstance().getConnection();
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT status, COUNT(*) cnt FROM Room GROUP BY status");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    HBox entry = new HBox(10);
                    entry.setAlignment(Pos.CENTER_LEFT);
                    Label badge = UIHelper.statusBadge(rs.getString("status"));
                    Region sp = UIHelper.spacer();
                    Label cnt = new Label(rs.getString("cnt") + " rooms");
                    cnt.getStyleClass().add("text-secondary");
                    entry.getChildren().addAll(badge, sp, cnt);
                    roomList.getChildren().add(entry);
                }
            }
        } catch (Exception e) {
            roomList.getChildren().add(new Label("No rooms yet.") {{
                getStyleClass().add("text-secondary");
            }});
        }
        if (roomList.getChildren().isEmpty()) {
            roomList.getChildren().add(new Label("No rooms.") {{
                getStyleClass().add("text-secondary");
            }});
        }

        roomCard.getChildren().addAll(roomTitle, roomList);
        row.getChildren().addAll(auditCard, roomCard);
        return row;
    }

    public VBox getRoot() { return root; }
}
