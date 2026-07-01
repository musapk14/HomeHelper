package ui.views;

import engine.SimulationEngine;
import javafx.collections.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import ui.UIHelper;

import java.util.List;

/**
 * SimulationView – UC-10 Policy Change Simulator.
 * Runs what-if scenarios without touching live data.
 */
public class SimulationView {

    private final VBox root = new VBox(20);
    private final SimulationEngine simEngine = new SimulationEngine();

    // Deltas table
    private final ObservableList<String[]> deltaData = FXCollections.observableArrayList();
    private TableView<String[]> deltaTable;

    public SimulationView() {
        build();
    }

    private void build() {
        root.setStyle("-fx-background-color: transparent;");
        UIHelper.playEntranceAnimation(root);

        VBox header = UIHelper.pageHeader("Policy Simulator",
            "UC-10 — Model what-if scenarios without modifying live data");

        HBox mainRow = new HBox(20);
        VBox.setVgrow(mainRow, Priority.ALWAYS);

        mainRow.getChildren().addAll(buildConfigPanel(), buildResultsPanel());
        root.getChildren().addAll(header, mainRow);
    }

    // ── Left: Config Panel ────────────────────────────────────────
    private VBox buildConfigPanel() {
        VBox card = UIHelper.card();
        card.setPrefWidth(360);
        card.setMaxWidth(360);

        Label title = new Label("⚙️  Simulation Parameters");
        title.getStyleClass().add("text-subheading");

        Label badge = new Label("🔒 Read-Only — No live data modified");
        badge.setStyle("-fx-background-color: #1e4d36; -fx-text-fill: #43c98a; " +
                       "-fx-background-radius: 6; -fx-padding: 4 12; -fx-font-size: 11px;");

        // Rent multiplier slider
        Label rentLbl = new Label("Rent Multiplier: 1.00×");
        rentLbl.getStyleClass().add("text-label");
        Slider rentSlider = new Slider(0.5, 2.0, 1.0);
        rentSlider.setBlockIncrement(0.05);
        rentSlider.setMajorTickUnit(0.5);
        rentSlider.setShowTickMarks(true);
        rentSlider.setStyle("-fx-control-inner-background: #2a2d4a;");
        rentSlider.valueProperty().addListener((obs, o, n) ->
            rentLbl.setText(String.format("Rent Multiplier: %.2f×  (%+.0f%%)",
                n.doubleValue(), (n.doubleValue() - 1.0) * 100)));

        // AC surcharge override
        TextField fAC = new TextField("0");
        fAC.setPromptText("0 = use default (2000 PKR)");
        fAC.getStyleClass().add("text-field");
        Label acHint = new Label("Leave 0 to keep current AC surcharge");
        acHint.getStyleClass().add("text-secondary");

        // Food surcharge override
        TextField fFood = new TextField("0");
        fFood.setPromptText("0 = use default (3500 PKR)");
        fFood.getStyleClass().add("text-field");
        Label foodHint = new Label("Leave 0 to keep current food surcharge");
        foodHint.getStyleClass().add("text-secondary");

        // Scope selector
        ComboBox<String> scopeCombo = new ComboBox<>();
        scopeCombo.getItems().addAll("All Residents","Floor 1","Floor 2","Type:Single","Type:Double","Type:Triple");
        scopeCombo.setValue("All Residents");
        scopeCombo.getStyleClass().add("combo-box");
        scopeCombo.setMaxWidth(Double.MAX_VALUE);

        TextField fAdmin = new TextField("ADMIN");
        fAdmin.getStyleClass().add("text-field");

        // Summary preview
        VBox previewBox = new VBox(6);
        previewBox.setStyle("-fx-background-color: #161726; -fx-padding: 14; -fx-background-radius: 8;");
        Label previewTitle = new Label("What will be simulated:");
        previewTitle.getStyleClass().add("text-label");
        Label previewText = new Label("→ Recalculate all fees with the selected parameters\n→ Show delta (current vs projected) per resident\n→ NO database writes");
        previewText.getStyleClass().add("text-secondary");
        previewText.setWrapText(true);
        previewBox.getChildren().addAll(previewTitle, previewText);

        Button btnRun = new Button("▶  Run Simulation");
        UIHelper.addClickEffect(btnRun);
        btnRun.getStyleClass().add("btn-primary");
        btnRun.setMaxWidth(Double.MAX_VALUE);
        btnRun.setStyle(btnRun.getStyle() + "-fx-font-size: 14px; -fx-padding: 12 20;");
        btnRun.setOnAction(e -> runSimulation(rentSlider, fAC, fFood, scopeCombo, fAdmin));

        card.getChildren().addAll(title, badge,
            rentLbl, rentSlider,
            UIHelper.formField("AC Surcharge Override (PKR)", fAC), acHint,
            UIHelper.formField("Food Surcharge Override (PKR)", fFood), foodHint,
            UIHelper.formField("Scope", scopeCombo),
            UIHelper.formField("Performed By", fAdmin),
            previewBox, btnRun);
        return card;
    }

    // ── Right: Results Panel ──────────────────────────────────────
    private VBox buildResultsPanel() {
        VBox panel = new VBox(16);
        HBox.setHgrow(panel, Priority.ALWAYS);

        // Summary card
        VBox summaryCard = UIHelper.card();
        Label summaryTitle = new Label("Simulation Results");
        summaryTitle.getStyleClass().add("text-subheading");

        TextArea summaryArea = new TextArea();
        summaryArea.setEditable(false);
        summaryArea.setPrefHeight(160);
        summaryArea.getStyleClass().add("text-area");
        summaryArea.setStyle("-fx-font-family: 'Consolas', 'Courier New', monospace; -fx-font-size: 12px;");
        summaryArea.setText("Run a simulation to see results here.\n\n" +
            "The simulator clones the current state in memory,\n" +
            "applies the policy parameters, and shows projected\n" +
            "fee changes without touching any live data.");
        summaryCard.getChildren().addAll(summaryTitle, summaryArea);

        // Delta table
        VBox deltaCard = UIHelper.card();
        VBox.setVgrow(deltaCard, Priority.ALWAYS);
        Label deltaTitle = new Label("Per-Resident Fee Deltas");
        deltaTitle.getStyleClass().add("text-subheading");

        deltaTable = buildDeltaTable();
        VBox.setVgrow(deltaTable, Priority.ALWAYS);
        deltaCard.getChildren().addAll(deltaTitle, deltaTable);

        // Store reference for later update
        this.summaryAreaRef = summaryArea;

        panel.getChildren().addAll(summaryCard, deltaCard);
        return panel;
    }

    private TextArea summaryAreaRef;

    @SuppressWarnings("unchecked")
    private TableView<String[]> buildDeltaTable() {
        TableView<String[]> tv = new TableView<>(deltaData);
        tv.getStyleClass().add("table-view");
        tv.setPlaceholder(new Label("No simulation run yet."));
        tv.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        String[] hdrs  = {"Resident ID","Name","Room","Current Fee","Projected Fee","Delta","% Change"};
        int[]    widths = {110,150,80,110,110,110,90};
        for (int i = 0; i < hdrs.length; i++) {
            final int idx = i;
            TableColumn<String[],String> col = new TableColumn<>(hdrs[i]);
            col.setCellValueFactory(cd -> new javafx.beans.property.SimpleStringProperty(
                idx < cd.getValue().length ? cd.getValue()[idx] : ""));
            col.setPrefWidth(widths[i]);
            if (i == 5) { // Delta column — color code
                col.setCellFactory(c -> new TableCell<>() {
                    @Override protected void updateItem(String val, boolean empty) {
                        super.updateItem(val, empty);
                        if (empty || val == null) { setText(null); setStyle(""); return; }
                        setText(val);
                        try {
                            double d = Double.parseDouble(val.replaceAll("[^0-9.\\-]", ""));
                            setStyle(d > 0 ? "-fx-text-fill: #ff5c5c;" : d < 0 ? "-fx-text-fill: #43c98a;" : "");
                        } catch (Exception ex) { setStyle(""); }
                    }
                });
            }
            tv.getColumns().add(col);
        }
        return tv;
    }

    private void runSimulation(Slider rentSlider, TextField fAC, TextField fFood,
                                ComboBox<String> scopeCombo, TextField fAdmin) {
        SimulationEngine.SimPolicy policy = new SimulationEngine.SimPolicy();
        policy.rentMultiplier = rentSlider.getValue();
        try { policy.acSurchargeOverride   = Double.parseDouble(fAC.getText().trim());   } catch (Exception ignored) {}
        try { policy.foodSurchargeOverride = Double.parseDouble(fFood.getText().trim()); } catch (Exception ignored) {}
        policy.scope = scopeCombo.getValue();

        String admin = fAdmin.getText().trim().isBlank() ? "ADMIN" : fAdmin.getText().trim();

        SimulationEngine.SimResult result;
        try {
            result = simEngine.runSimulation(policy, admin);
        } catch (Exception e) {
            UIHelper.showError("Simulation Error", e.getMessage()); return;
        }

        summaryAreaRef.setText(result.getSummary());

        // Populate delta table
        deltaData.clear();
        List<SimulationEngine.ResidentDelta> deltas = result.getDeltas();
        for (SimulationEngine.ResidentDelta d : deltas) {
            double delta = d.projectedFee - d.currentFee;
            double pct   = d.currentFee > 0 ? (delta / d.currentFee * 100) : 0;
            deltaData.add(new String[]{
                d.residentId,
                d.residentName,
                d.roomNumber + " (" + d.roomType + ")",
                String.format("%.2f", d.currentFee),
                String.format("%.2f", d.projectedFee),
                String.format("%.2f", delta),
                String.format("%+.1f%%", pct)
            });
        }
    }

    public VBox getRoot() { return root; }
}
