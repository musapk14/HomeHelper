package ui.views;

import dao.FeeAdjustmentDAO;
import dao.ResidentDAO;
import db.DatabaseConnection;
import engine.FeeCalculator;
import javafx.collections.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import model.FeeAdjustment;
import model.Resident;
import ui.UIHelper;

import java.sql.*;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * FeesView – UC-04 Generate Fee Ledger + UC-05 Apply Adjustments.
 */
public class FeesView {

    private final VBox root = new VBox(20);
    private final FeeCalculator calcEngine = new FeeCalculator();
    private final FeeAdjustmentDAO adjDAO  = new FeeAdjustmentDAO();
    private final ResidentDAO resDAO       = new ResidentDAO();

    // Ledger table data: ledgerId, residentId, name, period, total, status
    private final ObservableList<String[]> ledgerData = FXCollections.observableArrayList();
    private TableView<String[]> ledgerTable;

    public FeesView() {
        build();
        loadLedgers();
    }

    private void build() {
        root.setStyle("-fx-background-color: transparent;");
        UIHelper.playEntranceAnimation(root);

        VBox header = UIHelper.pageHeader("Fee Ledger",
            "UC-04 — Generate fee ledgers | UC-05 — Apply discounts, penalties & scholarships");

        TabPane tabs = new TabPane();
        tabs.getStyleClass().add("tab-pane");
        VBox.setVgrow(tabs, Priority.ALWAYS);

        Tab ledgerTab = new Tab("📋  Ledgers");
        ledgerTab.setClosable(false);
        ledgerTab.setContent(buildLedgerTab());

        Tab adjTab = new Tab("⚖️  Adjustments");
        adjTab.setClosable(false);
        adjTab.setContent(buildAdjustmentTab());

        Tab genTab = new Tab("⚡  Generate Ledger");
        genTab.setClosable(false);
        genTab.setContent(buildGenerateTab());

        tabs.getTabs().addAll(genTab, ledgerTab, adjTab);

        root.getChildren().addAll(header, tabs);
    }

    // ── Generate Tab ──────────────────────────────────────────────
    private VBox buildGenerateTab() {
        VBox pane = new VBox(20);
        pane.setPadding(new Insets(20, 0, 0, 0));

        HBox row = new HBox(20);

        VBox formCard = UIHelper.card();
        formCard.setPrefWidth(400);
        formCard.setMaxWidth(400);

        Label title = new Label("Generate New Ledger");
        title.getStyleClass().add("text-subheading");

        ComboBox<Resident> resPicker = new ComboBox<>();
        try { resPicker.getItems().addAll(resDAO.getAllResidents()); }
        catch (Exception ignored) {}
        resPicker.setConverter(new javafx.util.StringConverter<>() {
            public String toString(Resident r) { return r == null ? "" : r.getResidentId() + " — " + r.getName(); }
            public Resident fromString(String s) { return null; }
        });
        resPicker.getStyleClass().add("combo-box");
        resPicker.setMaxWidth(Double.MAX_VALUE);

        // Billing period picker: MMM-YYYY format
        ComboBox<String> periodPicker = new ComboBox<>();
        LocalDate d = LocalDate.now();
        for (int i = -2; i <= 3; i++) {
            LocalDate m = d.plusMonths(i);
            periodPicker.getItems().add(m.format(java.time.format.DateTimeFormatter.ofPattern("MMM-yyyy")));
        }
        periodPicker.setValue(d.format(java.time.format.DateTimeFormatter.ofPattern("MMM-yyyy")));
        periodPicker.getStyleClass().add("combo-box");

        // Info panel
        VBox infoBox = new VBox(6);
        infoBox.setStyle("-fx-background-color: #161726; -fx-padding: 16; -fx-background-radius: 8;");
        Label feeInfo = new Label("Fee Structure");
        feeInfo.getStyleClass().add("text-label");
        String[] feeRows = {
            "Single room     : PKR 8,000 / month",
            "Double room     : PKR 6,000 / month",
            "Triple room     : PKR 4,500 / month",
            "AC surcharge    : PKR 2,000 / month",
            "Food surcharge  : PKR 3,500 / month",
            "(Prorated for mid-month move-ins)"
        };
        infoBox.getChildren().add(feeInfo);
        for (String s : feeRows) {
            Label l = new Label(s);
            l.getStyleClass().add("text-secondary");
            infoBox.getChildren().add(l);
        }

        TextArea resultArea = new TextArea();
        resultArea.setEditable(false);
        resultArea.setPromptText("Ledger generation result will appear here...");
        resultArea.setPrefHeight(120);
        resultArea.getStyleClass().add("text-area");
        resultArea.setWrapText(true);

        Button btnGenerate = new Button("⚡  Generate Ledger");
        UIHelper.addClickEffect(btnGenerate);
        btnGenerate.getStyleClass().add("btn-primary");
        btnGenerate.setMaxWidth(Double.MAX_VALUE);
        btnGenerate.setOnAction(e -> {
            Resident r = resPicker.getValue();
            String period = periodPicker.getValue();
            if (r == null) { UIHelper.showError("Validation", "Select a resident."); return; }
            boolean ok = calcEngine.generateLedger(r.getResidentId(), period);
            if (ok) {
                resultArea.setText("✅ Ledger generated for " + r.getName() + "\nPeriod: " + period
                    + "\n\nSwitch to the Ledgers tab to view it.");
                loadLedgers();
            } else {
                resultArea.setText("❌ Ledger generation failed.\nPossible reasons:\n" +
                    "• Resident not Verified\n• No active room allocation\n" +
                    "• Ledger already exists for this period");
            }
        });

        formCard.getChildren().addAll(title,
            UIHelper.formField("Resident", resPicker),
            UIHelper.formField("Billing Period", periodPicker),
            infoBox, btnGenerate, resultArea);

        row.getChildren().add(formCard);
        pane.getChildren().add(row);
        return pane;
    }

    // ── Ledger Table Tab ──────────────────────────────────────────
    @SuppressWarnings("unchecked")
    private VBox buildLedgerTab() {
        VBox pane = new VBox(16);
        pane.setPadding(new Insets(20, 0, 0, 0));

        Button btnRefresh = new Button("↺  Refresh");
        btnRefresh.getStyleClass().add("btn-ghost");
        btnRefresh.setOnAction(e -> loadLedgers());
        HBox toolbar = UIHelper.toolbar(UIHelper.spacer(), btnRefresh);

        ledgerTable = new TableView<>(ledgerData);
        ledgerTable.getStyleClass().add("table-view");
        ledgerTable.setPlaceholder(new Label("No ledgers found."));
        ledgerTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        VBox.setVgrow(ledgerTable, Priority.ALWAYS);

        String[] headers = {"Ledger ID","Resident ID","Name","Period","Total (PKR)","Status"};
        int[] widths = {140,120,160,110,120,100};
        for (int i = 0; i < headers.length; i++) {
            final int idx = i;
            TableColumn<String[],String> col = new TableColumn<>(headers[i]);
            col.setCellValueFactory(cd -> new javafx.beans.property.SimpleStringProperty(
                idx < cd.getValue().length ? cd.getValue()[idx] : ""));
            col.setPrefWidth(widths[i]);
            if (i == 5) { // Status badge
                col.setCellFactory(c -> new TableCell<>() {
                    @Override protected void updateItem(String s, boolean empty) {
                        super.updateItem(s, empty);
                        if (empty || s == null) { setGraphic(null); return; }
                        setGraphic(UIHelper.statusBadge(s.toLowerCase()));
                    }
                });
            }
            if (i == 4) { // Amount right-align
                col.setStyle("-fx-alignment: CENTER_RIGHT;");
            }
            ledgerTable.getColumns().add(col);
        }

        pane.getChildren().addAll(toolbar, ledgerTable);
        return pane;
    }

    // ── Adjustments Tab ───────────────────────────────────────────
    private VBox buildAdjustmentTab() {
        VBox pane = new VBox(20);
        pane.setPadding(new Insets(20, 0, 0, 0));

        HBox row = new HBox(20);

        VBox formCard = UIHelper.card();
        formCard.setPrefWidth(420);
        formCard.setMaxWidth(420);

        Label title = new Label("Apply Adjustment");
        title.getStyleClass().add("text-subheading");

        TextField fLedgerId = new TextField();
        fLedgerId.setPromptText("Ledger ID (from Ledgers tab)");
        fLedgerId.getStyleClass().add("text-field");

        // Allow selection from table
        Label hint = new Label("Tip: Click a ledger row to auto-fill the ID below.");
        hint.getStyleClass().add("text-secondary");
        ledgerTable = ledgerTable == null ? new TableView<>() : ledgerTable;

        ComboBox<String> typeCombo = new ComboBox<>();
        typeCombo.getItems().addAll("Discount", "Penalty", "Scholarship");
        typeCombo.setValue("Discount");
        typeCombo.getStyleClass().add("combo-box");

        TextField fReason = new TextField();
        fReason.setPromptText("Reason for adjustment");
        fReason.getStyleClass().add("text-field");

        TextField fAmount = new TextField();
        fAmount.setPromptText("Amount in PKR");
        fAmount.getStyleClass().add("text-field");

        Label amtHint = new Label("Discount/Scholarship: enter positive → treated as negative\nPenalty: enter positive → adds to total (max 5000 PKR)");
        amtHint.getStyleClass().add("text-secondary");
        amtHint.setWrapText(true);

        TextField fAppliedBy = new TextField("ADMIN");
        fAppliedBy.getStyleClass().add("text-field");

        TextArea adjResult = new TextArea();
        adjResult.setEditable(false);
        adjResult.setPrefHeight(100);
        adjResult.getStyleClass().add("text-area");

        Button btnApply = new Button("✅  Apply Adjustment");
        UIHelper.addClickEffect(btnApply);
        btnApply.getStyleClass().add("btn-primary");
        btnApply.setMaxWidth(Double.MAX_VALUE);
        btnApply.setOnAction(e -> {
            String ledgerId = fLedgerId.getText().trim();
            String type     = typeCombo.getValue();
            String reason   = fReason.getText().trim();
            String appliedBy= fAppliedBy.getText().trim();
            if (ledgerId.isBlank() || reason.isBlank() || fAmount.getText().isBlank()) {
                UIHelper.showError("Validation", "All fields are required."); return;
            }
            double amt;
            try { amt = Double.parseDouble(fAmount.getText().trim()); }
            catch (NumberFormatException ex) { UIHelper.showError("Validation", "Amount must be a number."); return; }

            // Flip sign for discounts/scholarships
            if ((type.equals("Discount") || type.equals("Scholarship")) && amt > 0) amt = -amt;

            String adjId = "ADJ-" + UUID.randomUUID().toString().substring(0,8).toUpperCase();
            FeeAdjustment adj = new FeeAdjustment(adjId, ledgerId, type, reason, amt, LocalDate.now(), appliedBy);
            boolean ok = adjDAO.applyAdjustment(adj);
            if (ok) {
                adjResult.setText("✅ Adjustment applied!\n" +
                    "ID: " + adjId + "\nType: " + type + "\nAmount: PKR " + amt);
                loadLedgers();
            } else {
                adjResult.setText("❌ Adjustment failed.\nCheck: ledger ID, eligibility, or penalty cap.");
            }
        });

        formCard.getChildren().addAll(title,
            UIHelper.formField("Ledger ID", fLedgerId),
            UIHelper.formField("Adjustment Type", typeCombo),
            UIHelper.formField("Reason", fReason),
            UIHelper.formField("Amount (PKR)", fAmount),
            amtHint,
            UIHelper.formField("Applied By", fAppliedBy),
            btnApply, adjResult);

        // History panel
        VBox histCard = UIHelper.card();
        HBox.setHgrow(histCard, Priority.ALWAYS);
        Label histTitle = new Label("Adjustment History");
        histTitle.getStyleClass().add("text-subheading");

        TextField fHistLedger = new TextField();
        fHistLedger.setPromptText("Enter Ledger ID to view history");
        fHistLedger.getStyleClass().add("text-field");

        ObservableList<FeeAdjustment> adjData = FXCollections.observableArrayList();
        TableView<FeeAdjustment> adjTable = new TableView<>(adjData);
        adjTable.getStyleClass().add("table-view");
        adjTable.setPlaceholder(new Label("Enter a ledger ID above."));
        VBox.setVgrow(adjTable, Priority.ALWAYS);
        buildAdjTable(adjTable);

        Button btnLoad = new Button("Load");
        btnLoad.getStyleClass().add("btn-ghost");
        btnLoad.setOnAction(e -> {
            adjData.clear();
            try { adjData.addAll(adjDAO.getAdjustmentsByLedger(fHistLedger.getText().trim())); }
            catch (Exception ex) { UIHelper.showError("Error", ex.getMessage()); }
        });

        // Auto-fill from ledger table selection
        ledgerTable.getSelectionModel().selectedItemProperty().addListener((obs, o, n) -> {
            if (n != null) {
                fLedgerId.setText(n[0]);
                fHistLedger.setText(n[0]);
            }
        });

        HBox histToolbar = new HBox(10, fHistLedger, btnLoad);
        histCard.getChildren().addAll(histTitle, histToolbar, adjTable);

        row.getChildren().addAll(formCard, histCard);
        pane.getChildren().add(row);
        return pane;
    }

    @SuppressWarnings("unchecked")
    private void buildAdjTable(TableView<FeeAdjustment> tv) {
        TableColumn<FeeAdjustment,String> c1 = new TableColumn<>("ID");
        c1.setCellValueFactory(cd -> new javafx.beans.property.SimpleStringProperty(cd.getValue().getAdjustmentId()));
        c1.setPrefWidth(130);

        TableColumn<FeeAdjustment,String> c2 = new TableColumn<>("Type");
        c2.setCellValueFactory(cd -> new javafx.beans.property.SimpleStringProperty(cd.getValue().getAdjustmentType()));
        c2.setPrefWidth(100);

        TableColumn<FeeAdjustment,String> c3 = new TableColumn<>("Reason");
        c3.setCellValueFactory(cd -> new javafx.beans.property.SimpleStringProperty(cd.getValue().getReason()));
        c3.setPrefWidth(160);

        TableColumn<FeeAdjustment,String> c4 = new TableColumn<>("Amount");
        c4.setCellValueFactory(cd -> new javafx.beans.property.SimpleStringProperty(
            String.format("%.2f", cd.getValue().getAmount())));
        c4.setPrefWidth(90);

        TableColumn<FeeAdjustment,String> c5 = new TableColumn<>("Date");
        c5.setCellValueFactory(cd -> new javafx.beans.property.SimpleStringProperty(
            cd.getValue().getAppliedDate() != null ? cd.getValue().getAppliedDate().toString() : ""));
        c5.setPrefWidth(110);

        tv.getColumns().addAll(c1, c2, c3, c4, c5);
        tv.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
    }

    private void loadLedgers() {
        ledgerData.clear();
        try {
            Connection conn = DatabaseConnection.getInstance().getConnection();
            String sql = "SELECT fl.ledgerId, fl.residentId, r.name, fl.billingPeriod, fl.totalAmount, fl.status " +
                         "FROM FeeLedger fl JOIN Resident r ON fl.residentId=r.residentId " +
                         "ORDER BY fl.billingPeriod DESC, r.name";
            try (PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ledgerData.add(new String[]{
                        rs.getString("ledgerId"),
                        rs.getString("residentId"),
                        rs.getString("name"),
                        rs.getString("billingPeriod"),
                        String.format("%.2f", rs.getDouble("totalAmount")),
                        rs.getString("status")
                    });
                }
            }
        } catch (Exception ignored) {}
    }

    public VBox getRoot() { return root; }
}
