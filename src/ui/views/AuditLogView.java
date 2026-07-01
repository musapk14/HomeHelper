package ui.views;

import dao.AuditLogDAO;
import javafx.collections.*;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import ui.UIHelper;

import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * AuditLogView – View the immutable audit trail across all UC events.
 */
public class AuditLogView {

    private final VBox root = new VBox(20);
    private final AuditLogDAO auditDAO = new AuditLogDAO();
    private final ObservableList<AuditLogDAO.AuditEntry> data = FXCollections.observableArrayList();
    private TableView<AuditLogDAO.AuditEntry> table;
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm:ss");

    public AuditLogView() {
        build();
        loadData(50);
    }

    private void build() {
        root.setStyle("-fx-background-color: transparent;");
        UIHelper.playEntranceAnimation(root);

        HBox headerRow = new HBox(16);
        headerRow.setAlignment(Pos.CENTER_LEFT);
        VBox header = UIHelper.pageHeader("Audit Log",
            "Immutable event trail — all state changes recorded here");
        HBox.setHgrow(header, Priority.ALWAYS);
        headerRow.getChildren().add(header);

        // Filter toolbar
        ComboBox<String> eventFilter = new ComboBox<>();
        eventFilter.getItems().addAll("All Events",
            "RESIDENT_REGISTERED", "ROOM_ALLOCATED", "ALLOCATION_ENDED",
            "ROOM_TRANSFERRED", "PAYMENT_RECORDED", "ADJUSTMENT_APPLIED",
            "LEDGER_GENERATED", "REPORT_GENERATED", "SIMULATION_RUN");
        eventFilter.setValue("All Events");
        eventFilter.getStyleClass().add("combo-box");

        ComboBox<String> entityFilter = new ComboBox<>();
        entityFilter.getItems().addAll("All Entities",
            "Resident","Room","RoomAllocation","FeeLedger","Payment","FeeAdjustment","SimulationSession");
        entityFilter.setValue("All Entities");
        entityFilter.getStyleClass().add("combo-box");

        TextField entityIdField = new TextField();
        entityIdField.setPromptText("Entity ID filter");
        entityIdField.getStyleClass().add("text-field");
        entityIdField.setPrefWidth(160);

        ComboBox<Integer> limitCombo = new ComboBox<>();
        limitCombo.getItems().addAll(25, 50, 100, 200, 500);
        limitCombo.setValue(50);
        limitCombo.getStyleClass().add("combo-box");

        Button btnApply = new Button("🔍  Apply Filters");
        UIHelper.addClickEffect(btnApply);
        btnApply.getStyleClass().add("btn-primary");
        btnApply.setOnAction(e -> {
            data.clear();
            String evType    = eventFilter.getValue();
            String enType    = entityFilter.getValue();
            String enId      = entityIdField.getText().trim();
            int    limit     = limitCombo.getValue();

            try {
                data.addAll(auditDAO.getFiltered(evType, enType, enId, limit));
            } catch (Exception ex) {
                UIHelper.showError("DB Error", ex.getMessage());
            }
        });

        Button btnRefresh = new Button("↺  Refresh");
        btnRefresh.getStyleClass().add("btn-ghost");
        btnRefresh.setOnAction(e -> loadData(limitCombo.getValue()));

        HBox toolbar = UIHelper.toolbar(
            eventFilter, entityFilter, entityIdField,
            new Label("Limit:") {{ getStyleClass().add("text-secondary"); }},
            limitCombo, btnApply, UIHelper.spacer(), btnRefresh);

        table = buildTable();
        VBox.setVgrow(table, Priority.ALWAYS);

        // Details panel
        TextArea detailArea = new TextArea();
        detailArea.setEditable(false);
        detailArea.setPrefHeight(90);
        detailArea.getStyleClass().add("text-area");
        detailArea.setStyle("-fx-font-family: 'Consolas', 'Courier New', monospace; -fx-font-size: 12px;");
        detailArea.setPromptText("Select an entry to view its details JSON here...");
        table.getSelectionModel().selectedItemProperty().addListener((obs, o, sel) -> {
            if (sel != null) {
                detailArea.setText(
                    "Log ID     : " + sel.getLogId() + "\n" +
                    "Event      : " + sel.getEventType() + "\n" +
                    "Entity     : " + sel.getEntityType() + " / " + sel.getEntityId() + "\n" +
                    "Performed  : " + sel.getPerformedBy() + "\n" +
                    "Timestamp  : " + (sel.getEventTimestamp() != null ? sel.getEventTimestamp().format(FMT) : "N/A") + "\n" +
                    "Details    : " + (sel.getDetails() != null ? sel.getDetails() : "(none)")
                );
            }
        });

        Label countLabel = new Label();
        countLabel.getStyleClass().add("text-secondary");
        data.addListener((javafx.collections.ListChangeListener<AuditLogDAO.AuditEntry>) c ->
            countLabel.setText(data.size() + " entries shown"));

        root.getChildren().addAll(headerRow, toolbar, table, detailArea, countLabel);
    }

    @SuppressWarnings("unchecked")
    private TableView<AuditLogDAO.AuditEntry> buildTable() {
        TableView<AuditLogDAO.AuditEntry> tv = new TableView<>(data);
        tv.getStyleClass().add("table-view");
        tv.setPlaceholder(new Label("No audit entries."));
        tv.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        TableColumn<AuditLogDAO.AuditEntry,String> cId = new TableColumn<>("Log ID");
        cId.setCellValueFactory(cd -> new javafx.beans.property.SimpleStringProperty(
            String.valueOf(cd.getValue().getLogId())));
        cId.setPrefWidth(70);

        TableColumn<AuditLogDAO.AuditEntry,String> cEvent = new TableColumn<>("Event Type");
        cEvent.setCellValueFactory(cd -> new javafx.beans.property.SimpleStringProperty(
            cd.getValue().getEventType()));
        cEvent.setPrefWidth(180);
        cEvent.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(String s, boolean empty) {
                super.updateItem(s, empty);
                if (empty || s == null) { setText(null); setStyle(""); return; }
                setText(s);
                String color = switch (s) {
                    case "RESIDENT_REGISTERED", "ROOM_ALLOCATED" -> "-fx-text-fill: #43c98a;";
                    case "PAYMENT_RECORDED"                      -> "-fx-text-fill: #7b8cff;";
                    case "ADJUSTMENT_APPLIED"                    -> "-fx-text-fill: #f5a623;";
                    case "ALLOCATION_ENDED", "SIMULATION_RUN"    -> "-fx-text-fill: #ff5c5c;";
                    default                                      -> "-fx-text-fill: #c8ccdf;";
                };
                setStyle(color);
            }
        });

        TableColumn<AuditLogDAO.AuditEntry,String> cEntityType = new TableColumn<>("Entity Type");
        cEntityType.setCellValueFactory(cd -> new javafx.beans.property.SimpleStringProperty(
            cd.getValue().getEntityType()));
        cEntityType.setPrefWidth(130);

        TableColumn<AuditLogDAO.AuditEntry,String> cEntityId = new TableColumn<>("Entity ID");
        cEntityId.setCellValueFactory(cd -> new javafx.beans.property.SimpleStringProperty(
            cd.getValue().getEntityId()));
        cEntityId.setPrefWidth(140);

        TableColumn<AuditLogDAO.AuditEntry,String> cPerformed = new TableColumn<>("Performed By");
        cPerformed.setCellValueFactory(cd -> new javafx.beans.property.SimpleStringProperty(
            cd.getValue().getPerformedBy()));
        cPerformed.setPrefWidth(110);

        TableColumn<AuditLogDAO.AuditEntry,String> cTime = new TableColumn<>("Timestamp");
        cTime.setCellValueFactory(cd -> new javafx.beans.property.SimpleStringProperty(
            cd.getValue().getEventTimestamp() != null
                ? cd.getValue().getEventTimestamp().format(FMT) : ""));
        cTime.setPrefWidth(160);

        tv.getColumns().addAll(cId, cEvent, cEntityType, cEntityId, cPerformed, cTime);
        return tv;
    }

    private void loadData(int limit) {
        data.clear();
        try { data.addAll(auditDAO.getRecent(limit)); }
        catch (Exception e) { UIHelper.showError("DB Error", e.getMessage()); }
    }

    public VBox getRoot() { return root; }
}
