package ui.views;

import dao.ResidentDAO;
import javafx.beans.property.*;
import javafx.collections.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;
import model.Resident;
import ui.UIHelper;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * ResidentsView – UC-01 + UC-12
 * Register, verify, flag, suspend, checkout residents.
 */
public class ResidentsView {

    private final VBox root = new VBox(20);
    private final ResidentDAO dao = new ResidentDAO();
    private final ObservableList<Resident> data = FXCollections.observableArrayList();
    private TableView<Resident> table;
    private TextField searchField;

    public ResidentsView() {
        build();
        loadData();
    }

    private void build() {
        root.setStyle("-fx-background-color: transparent;");
        UIHelper.playEntranceAnimation(root);

        // Header
        HBox headerRow = new HBox(16);
        headerRow.setAlignment(Pos.CENTER_LEFT);
        VBox header = UIHelper.pageHeader("Residents", "Manage resident registrations and status");
        HBox.setHgrow(header, Priority.ALWAYS);

        Button btnAdd = new Button("+ Register Resident");
        UIHelper.addClickEffect(btnAdd);
        btnAdd.getStyleClass().add("btn-primary");
        btnAdd.setOnAction(e -> showRegisterDialog());

        headerRow.getChildren().addAll(header, UIHelper.spacer(), btnAdd);

        // Toolbar
        searchField = new TextField();
        searchField.setPromptText("Search by name, ID or email…");
        searchField.getStyleClass().add("text-field");
        searchField.setPrefWidth(280);
        searchField.textProperty().addListener((obs, o, n) -> filterTable(n));

        ComboBox<String> statusFilter = new ComboBox<>();
        statusFilter.getItems().addAll("All", "Pending", "Verified", "Flagged", "Suspended", "CheckedOut");
        statusFilter.setValue("All");
        statusFilter.getStyleClass().add("combo-box");
        statusFilter.setOnAction(e -> filterByStatus(statusFilter.getValue()));

        Button btnRefresh = new Button("↺  Refresh");
        btnRefresh.getStyleClass().add("btn-ghost");
        btnRefresh.setOnAction(e -> loadData());

        HBox toolbar = UIHelper.toolbar(searchField, statusFilter, UIHelper.spacer(), btnRefresh);

        // Table
        table = buildTable();
        VBox.setVgrow(table, Priority.ALWAYS);

        // Action bar at bottom
        HBox actionBar = buildActionBar();

        root.getChildren().addAll(headerRow, toolbar, table, actionBar);
        VBox.setVgrow(table, Priority.ALWAYS);
    }

    @SuppressWarnings("unchecked")
    private TableView<Resident> buildTable() {
        TableView<Resident> tv = new TableView<>(data);
        tv.getStyleClass().add("table-view");
        tv.setPlaceholder(new Label("No residents found."));
        tv.getPlaceholder().getStyleClass().add("text-secondary");
        tv.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        TableColumn<Resident,String> colId    = new TableColumn<>("Resident ID");
        colId.setCellValueFactory(new PropertyValueFactory<>("residentId"));
        colId.setPrefWidth(120);

        TableColumn<Resident,String> colName  = new TableColumn<>("Name");
        colName.setCellValueFactory(new PropertyValueFactory<>("name"));
        colName.setPrefWidth(160);

        TableColumn<Resident,String> colEmail = new TableColumn<>("Email");
        colEmail.setCellValueFactory(new PropertyValueFactory<>("email"));
        colEmail.setPrefWidth(200);

        TableColumn<Resident,String> colGender= new TableColumn<>("Gender");
        colGender.setCellValueFactory(new PropertyValueFactory<>("gender"));
        colGender.setPrefWidth(80);

        TableColumn<Resident,String> colStatus= new TableColumn<>("Status");
        colStatus.setCellValueFactory(new PropertyValueFactory<>("status"));
        colStatus.setPrefWidth(120);
        colStatus.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                if (empty || status == null) { setGraphic(null); return; }
                setGraphic(UIHelper.statusBadge(status));
            }
        });

        TableColumn<Resident,LocalDate> colDate = new TableColumn<>("Enrolled");
        colDate.setCellValueFactory(new PropertyValueFactory<>("enrollmentDate"));
        colDate.setPrefWidth(120);

        tv.getColumns().addAll(colId, colName, colEmail, colGender, colStatus, colDate);
        return tv;
    }

    private HBox buildActionBar() {
        HBox bar = new HBox(10);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setStyle("-fx-background-color: #1e2035; -fx-padding: 14; -fx-background-radius: 10; -fx-border-color: #2a2d4a; -fx-border-radius: 10; -fx-border-width: 1;");

        Label hint = new Label("Select a resident to manage status:");
        hint.getStyleClass().add("text-secondary");

        Button btnVerify   = statusBtn("✅ Verify",    "#43c98a", "#1e4d36");
        Button btnFlag     = statusBtn("🚩 Flag",      "#f5a623", "#4d3a10");
        Button btnSuspend  = statusBtn("🔒 Suspend",   "#8c8fa8", "#20222e");
        Button btnCheckout = statusBtn("🚪 Check Out", "#7b8cff", "#1a1d40");

        btnVerify.setOnAction(e   -> updateStatus("Verified"));
        btnFlag.setOnAction(e     -> updateStatus("Flagged"));
        btnSuspend.setOnAction(e  -> updateStatus("Suspended"));
        btnCheckout.setOnAction(e -> updateStatus("CheckedOut"));

        bar.getChildren().addAll(hint, UIHelper.spacer(), btnVerify, btnFlag, btnSuspend, btnCheckout);
        return bar;
    }

    private Button statusBtn(String text, String fg, String bg) {
        Button btn = new Button(text);
        String baseStyle = "-fx-background-color: " + bg + "; -fx-text-fill: " + fg + "; "
                         + "-fx-background-radius: 8; -fx-padding: 8 16; -fx-cursor: hand; -fx-font-size: 12px;";
        btn.setStyle(baseStyle);
        btn.setOnMouseEntered(e -> btn.setStyle(baseStyle + "-fx-opacity: 0.85;"));
        btn.setOnMouseExited(e -> btn.setStyle(baseStyle));
        return btn;
    }

    // ── Dialog: Register ──────────────────────────────────────────
    private void showRegisterDialog() {
        Dialog<Resident> dlg = new Dialog<>();
        dlg.setTitle("Register New Resident");
        dlg.setHeaderText("UC-01 — Register Resident");

        DialogPane dp = dlg.getDialogPane();
        dp.getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        dp.setStyle("-fx-background-color: #1e2035;");

        GridPane grid = new GridPane();
        grid.setHgap(16); grid.setVgap(14);
        grid.setPadding(new Insets(20));

        TextField fName  = styled(new TextField(), "Name");
        TextField fEmail = styled(new TextField(), "Email");
        TextField fId    = styled(new TextField(), "Resident ID (auto-gen if blank)");
        ComboBox<String> fGender = new ComboBox<>();
        fGender.getItems().addAll("Male", "Female", "Other");
        fGender.setValue("Male");
        fGender.getStyleClass().add("combo-box");
        fGender.setPrefWidth(200);
        DatePicker fDate = new DatePicker(LocalDate.now());
        fDate.setStyle("-fx-background-color: #161726; -fx-border-color: #2a2d4a; -fx-border-radius: 8; -fx-background-radius: 8;");

        grid.add(formLabel("Resident ID"), 0, 0); grid.add(fId,     1, 0);
        grid.add(formLabel("Full Name"),   0, 1); grid.add(fName,   1, 1);
        grid.add(formLabel("Email"),       0, 2); grid.add(fEmail,  1, 2);
        grid.add(formLabel("Gender"),      0, 3); grid.add(fGender, 1, 3);
        grid.add(formLabel("Enrollment Date"), 0, 4); grid.add(fDate, 1, 4);

        dp.setContent(grid);
        GridPane.setHgrow(fName, Priority.ALWAYS);

        dlg.setResultConverter(btn -> {
            if (btn == ButtonType.OK) {
                String id = fId.getText().isBlank()
                    ? "R" + UUID.randomUUID().toString().substring(0,8).toUpperCase()
                    : fId.getText().trim();
                return new Resident(id, fName.getText().trim(), fEmail.getText().trim(),
                                    fGender.getValue(), fDate.getValue());
            }
            return null;
        });

        dlg.showAndWait().ifPresent(r -> {
            if (r.getName().isBlank() || r.getEmail().isBlank()) {
                UIHelper.showError("Validation Error", "Name and email are required.");
                return;
            }
            if (!r.getEmail().contains("@")) {
                UIHelper.showError("Validation Error", "Email must contain '@'.");
                return;
            }
            try {
                boolean ok = dao.registerResident(r);
                if (ok) {
                    UIHelper.showSuccess("Registered", r.getName() + " registered with status Pending.");
                    loadData();
                } else {
                    UIHelper.showError("Failed", "Could not register resident. Check DB.");
                }
            } catch (ResidentDAO.DuplicateEmailException ex) {
                UIHelper.showError("Duplicate Email", ex.getMessage());
            }
        });
    }

    private void updateStatus(String newStatus) {
        Resident sel = table.getSelectionModel().getSelectedItem();
        if (sel == null) {
            UIHelper.showError("No Selection", "Please select a resident first.");
            return;
        }
        if (!UIHelper.confirm("Confirm", "Set " + sel.getName() + " to " + newStatus + "?")) return;
        boolean ok = dao.updateStatus(sel.getResidentId(), newStatus);
        if (ok) { UIHelper.showSuccess("Updated", sel.getName() + " → " + newStatus); loadData(); }
        else    { UIHelper.showError("Failed", "Status update failed."); }
    }

    private void loadData() {
        data.clear();
        try { data.addAll(dao.getAllResidents()); }
        catch (Exception e) { UIHelper.showError("DB Error", e.getMessage()); }
    }

    private void filterTable(String query) {
        if (query == null || query.isBlank()) { loadData(); return; }
        String q = query.toLowerCase();
        data.clear();
        try {
            dao.getAllResidents().stream()
               .filter(r -> r.getName().toLowerCase().contains(q)
                         || r.getResidentId().toLowerCase().contains(q)
                         || r.getEmail().toLowerCase().contains(q))
               .forEach(data::add);
        } catch (Exception ignored) {}
    }

    private void filterByStatus(String status) {
        data.clear();
        try {
            if ("All".equals(status)) { data.addAll(dao.getAllResidents()); return; }
            data.addAll(dao.getAllByStatus(status));
        } catch (Exception ignored) {}
    }

    private TextField styled(TextField tf, String prompt) {
        tf.setPromptText(prompt);
        tf.getStyleClass().add("text-field");
        tf.setPrefWidth(200);
        return tf;
    }
    private Label formLabel(String txt) {
        Label l = new Label(txt);
        l.getStyleClass().add("text-label");
        return l;
    }

    public VBox getRoot() { return root; }
}
