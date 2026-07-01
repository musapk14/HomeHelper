package ui.views;

import dao.RoomDAO;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import model.Room;
import ui.UIHelper;

import java.util.Comparator;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * RoomsView - Manage room inventory, pricing, and occupancy heatmap.
 */
public class RoomsView {

    private final VBox root = new VBox(20);
    private final RoomDAO dao = new RoomDAO();
    private final ObservableList<Room> data = FXCollections.observableArrayList();
    private TableView<Room> table;
    private VBox heatmapContent;

    public RoomsView() {
        build();
        loadData();
    }

    private void build() {
        root.setStyle("-fx-background-color: transparent;");
        UIHelper.playEntranceAnimation(root);

        HBox headerRow = new HBox(16);
        headerRow.setAlignment(Pos.CENTER_LEFT);
        VBox header = UIHelper.pageHeader("Rooms", "Manage inventory, pricing, and a live occupancy heatmap");
        HBox.setHgrow(header, Priority.ALWAYS);

        Button btnAdd = new Button("+ Add Room");
        UIHelper.addClickEffect(btnAdd);
        btnAdd.getStyleClass().add("btn-primary");
        btnAdd.setOnAction(e -> showAddDialog());
        headerRow.getChildren().addAll(header, UIHelper.spacer(), btnAdd);

        ComboBox<String> typeFilter = new ComboBox<>();
        typeFilter.getItems().addAll("All Types", "Single", "Double", "Triple");
        typeFilter.setValue("All Types");
        typeFilter.getStyleClass().add("combo-box");

        ComboBox<String> statusFilter = new ComboBox<>();
        statusFilter.getItems().addAll("All Status", "Available", "Occupied", "Maintenance", "Restricted");
        statusFilter.setValue("All Status");
        statusFilter.getStyleClass().add("combo-box");

        Button btnRefresh = new Button("Refresh");
        btnRefresh.getStyleClass().add("btn-ghost");
        btnRefresh.setOnAction(e -> loadData());

        typeFilter.setOnAction(e -> applyFilter(typeFilter.getValue(), statusFilter.getValue()));
        statusFilter.setOnAction(e -> applyFilter(typeFilter.getValue(), statusFilter.getValue()));
        HBox toolbar = UIHelper.toolbar(typeFilter, statusFilter, UIHelper.spacer(), btnRefresh);

        TabPane tabs = new TabPane();
        tabs.getTabs().addAll(buildInventoryTab(), buildHeatmapTab());
        VBox.setVgrow(tabs, Priority.ALWAYS);

        root.getChildren().addAll(headerRow, toolbar, tabs);
    }

    private Tab buildInventoryTab() {
        Tab tab = new Tab("Inventory");
        tab.setClosable(false);

        VBox content = new VBox(16);
        table = buildTable();
        VBox.setVgrow(table, Priority.ALWAYS);
        content.getChildren().addAll(table, buildActionBar());
        tab.setContent(content);
        return tab;
    }

    private Tab buildHeatmapTab() {
        Tab tab = new Tab("Heatmap");
        tab.setClosable(false);

        heatmapContent = new VBox(18);
        heatmapContent.setFillWidth(true);

        ScrollPane scrollPane = new ScrollPane(heatmapContent);
        scrollPane.setFitToWidth(true);
        scrollPane.setPannable(true);
        tab.setContent(scrollPane);
        return tab;
    }

    @SuppressWarnings("unchecked")
    private TableView<Room> buildTable() {
        TableView<Room> tv = new TableView<>(data);
        tv.getStyleClass().add("table-view");
        tv.setPlaceholder(new Label("No rooms found."));
        tv.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        TableColumn<Room, String> colId = col("Room ID");
        colId.setCellValueFactory(new PropertyValueFactory<>("roomId"));

        TableColumn<Room, String> colNum = col("Number");
        colNum.setCellValueFactory(new PropertyValueFactory<>("roomNumber"));

        TableColumn<Room, Integer> colFloor = col("Floor");
        colFloor.setCellValueFactory(new PropertyValueFactory<>("floor"));

        TableColumn<Room, String> colType = col("Type");
        colType.setCellValueFactory(new PropertyValueFactory<>("type"));

        TableColumn<Room, String> colOcc = col("Occupancy");
        colOcc.setCellValueFactory(cd -> new javafx.beans.property.SimpleStringProperty(
            cd.getValue().getCurrentOccupancy() + " / " + cd.getValue().getMaxCapacity()));

        TableColumn<Room, String> colBase = col("Base Price");
        colBase.setCellValueFactory(cd -> new javafx.beans.property.SimpleStringProperty(
            String.format("%.0f", cd.getValue().getBasePrice())));

        TableColumn<Room, String> colAcPrice = col("AC Fee");
        colAcPrice.setCellValueFactory(cd -> new javafx.beans.property.SimpleStringProperty(
            String.format("%.0f", cd.getValue().getAcSurcharge())));

        TableColumn<Room, String> colFoodPrice = col("Food Fee");
        colFoodPrice.setCellValueFactory(cd -> new javafx.beans.property.SimpleStringProperty(
            String.format("%.0f", cd.getValue().getFoodSurcharge())));

        TableColumn<Room, String> colStatus = col("Status");
        colStatus.setCellValueFactory(new PropertyValueFactory<>("status"));
        colStatus.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                if (empty || status == null) {
                    setGraphic(null);
                    return;
                }
                setGraphic(UIHelper.statusBadge(status));
            }
        });

        tv.getColumns().addAll(colId, colNum, colFloor, colType, colOcc, colBase, colAcPrice, colFoodPrice, colStatus);
        return tv;
    }

    private HBox buildActionBar() {
        HBox bar = new HBox(10);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setStyle("-fx-background-color: #1e2035; -fx-padding: 14; -fx-background-radius: 10; "
            + "-fx-border-color: #2a2d4a; -fx-border-radius: 10; -fx-border-width: 1;");

        Label hint = new Label("Select a room to change status:");
        hint.getStyleClass().add("text-secondary");

        Button btnAvail = statusBtn("Available", "#43c98a", "#1e4d36");
        Button btnMaint = statusBtn("Maintenance", "#f5a623", "#4d3a10");
        Button btnRestr = statusBtn("Restricted", "#ff5c5c", "#4d1e1e");

        btnAvail.setOnAction(e -> changeStatus("Available"));
        btnMaint.setOnAction(e -> changeStatus("Maintenance"));
        btnRestr.setOnAction(e -> changeStatus("Restricted"));

        bar.getChildren().addAll(hint, UIHelper.spacer(), btnAvail, btnMaint, btnRestr);
        return bar;
    }

    private Button statusBtn(String text, String fg, String bg) {
        Button btn = new Button(text);
        btn.setStyle("-fx-background-color: " + bg + "; -fx-text-fill: " + fg + "; "
            + "-fx-background-radius: 8; -fx-padding: 8 16; -fx-cursor: hand; -fx-font-size: 12px;");
        return btn;
    }

    private void showAddDialog() {
        Dialog<Room> dlg = new Dialog<>();
        dlg.setTitle("Add Room");
        dlg.setHeaderText("Add a room with custom pricing");
        DialogPane dp = dlg.getDialogPane();
        dp.getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        dp.setStyle("-fx-background-color: #1e2035;");

        GridPane grid = new GridPane();
        grid.setHgap(16);
        grid.setVgap(14);
        grid.setPadding(new Insets(20));

        TextField fId = tf("e.g. RM-101");
        TextField fNum = tf("e.g. 101");
        Spinner<Integer> fFloor = new Spinner<>(1, 20, 1);
        fFloor.getStyleClass().add("spinner");
        fFloor.setPrefWidth(120);

        ComboBox<String> fType = new ComboBox<>();
        fType.getItems().addAll("Single", "Double", "Triple");
        fType.setValue("Single");
        fType.getStyleClass().add("combo-box");

        Label capValue = new Label("1 bed");
        Label defaultPriceHint = new Label("Base 8000 | AC 2000 | Food 3500");
        defaultPriceHint.getStyleClass().add("text-secondary");

        Spinner<Double> basePrice = moneySpinner(Room.defaultBasePriceForType("Single"));
        Spinner<Double> acPrice = moneySpinner(Room.defaultAcSurcharge());
        Spinner<Double> foodPrice = moneySpinner(Room.defaultFoodSurcharge());

        fType.valueProperty().addListener((obs, oldValue, newValue) -> {
            int capacity = Room.capacityForType(newValue);
            capValue.setText(capacity + (capacity == 1 ? " bed" : " beds"));
            basePrice.getValueFactory().setValue(Room.defaultBasePriceForType(newValue));
            acPrice.getValueFactory().setValue(Room.defaultAcSurcharge());
            foodPrice.getValueFactory().setValue(Room.defaultFoodSurcharge());
            defaultPriceHint.setText(String.format("Base %.0f | AC %.0f | Food %.0f",
                Room.defaultBasePriceForType(newValue), Room.defaultAcSurcharge(), Room.defaultFoodSurcharge()));
        });

        CheckBox cbAC = new CheckBox("Has AC");
        cbAC.getStyleClass().add("check-box");
        CheckBox cbFood = new CheckBox("Has Food");
        cbFood.getStyleClass().add("check-box");

        grid.add(lbl("Room ID"), 0, 0);       grid.add(fId, 1, 0);
        grid.add(lbl("Number"), 0, 1);        grid.add(fNum, 1, 1);
        grid.add(lbl("Floor"), 0, 2);         grid.add(fFloor, 1, 2);
        grid.add(lbl("Type"), 0, 3);          grid.add(fType, 1, 3);
        grid.add(lbl("Capacity"), 0, 4);      grid.add(capValue, 1, 4);
        grid.add(lbl("Price Hint"), 0, 5);    grid.add(defaultPriceHint, 1, 5);
        grid.add(lbl("Base Price"), 0, 6);    grid.add(basePrice, 1, 6);
        grid.add(lbl("AC Surcharge"), 0, 7);  grid.add(acPrice, 1, 7);
        grid.add(lbl("Food Surcharge"), 0, 8);grid.add(foodPrice, 1, 8);
        HBox checks = new HBox(20, cbAC, cbFood);
        grid.add(lbl("Amenities"), 0, 9);     grid.add(checks, 1, 9);
        dp.setContent(grid);

        dlg.setResultConverter(button -> {
            if (button != ButtonType.OK) {
                return null;
            }
            return new Room(
                fId.getText().trim(),
                fNum.getText().trim(),
                fFloor.getValue(),
                fType.getValue(),
                cbAC.isSelected(),
                cbFood.isSelected(),
                Room.capacityForType(fType.getValue()),
                basePrice.getValue(),
                acPrice.getValue(),
                foodPrice.getValue()
            );
        });

        dlg.showAndWait().ifPresent(room -> {
            if (room.getRoomId().isBlank()) {
                UIHelper.showError("Validation", "Room ID is required.");
                return;
            }
            if (dao.existsByFloorAndRoomNumber(room.getFloor(), room.getRoomNumber(), null)) {
                UIHelper.showError("Duplicate Room", "Room number " + room.getRoomNumber()
                    + " already exists on floor " + room.getFloor() + ".");
                return;
            }
            boolean ok = dao.addRoom(room);
            if (ok) {
                UIHelper.showSuccess("Added", "Room " + room.getRoomNumber() + " added with custom pricing.");
                loadData();
            } else {
                UIHelper.showError("Failed", "Could not add room. Check room ID and floor/room-number uniqueness.");
            }
        });
    }

    private void changeStatus(String status) {
        Room selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UIHelper.showError("No Selection", "Select a room first.");
            return;
        }
        if (!UIHelper.confirm("Confirm", "Set room " + selected.getRoomNumber() + " to " + status + "?")) {
            return;
        }
        boolean ok = dao.updateStatus(selected.getRoomId(), status);
        if (ok) {
            UIHelper.showSuccess("Updated", "Room status -> " + status);
            loadData();
        } else {
            UIHelper.showError("Failed", "Could not update status.");
        }
    }

    private void loadData() {
        data.clear();
        try {
            data.addAll(dao.getAllRooms());
            renderHeatmap(dao.getAllRooms());
        } catch (Exception e) {
            UIHelper.showError("DB Error", e.getMessage());
        }
    }

    private void applyFilter(String type, String status) {
        data.clear();
        try {
            var filtered = dao.getAllRooms().stream()
                .filter(r -> "All Types".equals(type) || type.equals(r.getType()))
                .filter(r -> "All Status".equals(status) || status.equals(r.getStatus()))
                .toList();
            data.addAll(filtered);
            renderHeatmap(filtered);
        } catch (Exception ignored) {}
    }

    private void renderHeatmap(java.util.List<Room> rooms) {
        if (heatmapContent == null) {
            return;
        }
        heatmapContent.getChildren().clear();

        if (rooms.isEmpty()) {
            heatmapContent.getChildren().add(new Label("No rooms to display."));
            return;
        }

        Map<Integer, java.util.List<Room>> byFloor = rooms.stream()
            .sorted(Comparator.comparingInt(Room::getFloor).thenComparing(Room::getRoomNumber))
            .collect(Collectors.groupingBy(Room::getFloor, java.util.LinkedHashMap::new, Collectors.toList()));

        for (Map.Entry<Integer, java.util.List<Room>> entry : byFloor.entrySet()) {
            VBox floorBox = new VBox(12);
            Label floorLabel = new Label("Floor " + entry.getKey());
            floorLabel.getStyleClass().add("text-subheading");

            FlowPane cards = new FlowPane();
            cards.setHgap(12);
            cards.setVgap(12);

            for (Room room : entry.getValue()) {
                cards.getChildren().add(roomHeatCard(room));
            }

            floorBox.getChildren().addAll(floorLabel, cards);
            heatmapContent.getChildren().add(floorBox);
        }
    }

    private VBox roomHeatCard(Room room) {
        VBox card = new VBox(8);
        card.setPadding(new Insets(14));
        card.setPrefWidth(190);
        card.setMinHeight(150);
        card.setStyle("-fx-background-radius: 12; -fx-border-radius: 12; -fx-border-width: 1; "
            + occupancyStyle(room));

        Label title = new Label("Room " + room.getRoomNumber());
        title.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #f1f5f9;");

        Label meta = new Label("Type: " + room.getType() + " | Beds: " + room.getCurrentOccupancy() + "/" + room.getMaxCapacity());
        meta.getStyleClass().add("text-secondary");
        meta.setWrapText(true);

        Label pricing = new Label(String.format("Base %.0f | AC %.0f | Food %.0f",
            room.getBasePrice(), room.getAcSurcharge(), room.getFoodSurcharge()));
        pricing.getStyleClass().add("text-secondary");
        pricing.setWrapText(true);

        Label status = UIHelper.statusBadge(room.getStatus());
        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        card.getChildren().addAll(title, meta, pricing, spacer, status);
        return card;
    }

    private String occupancyStyle(Room room) {
        double ratio = room.getMaxCapacity() == 0 ? 0 : (double) room.getCurrentOccupancy() / room.getMaxCapacity();
        if ("Maintenance".equalsIgnoreCase(room.getStatus()) || "Restricted".equalsIgnoreCase(room.getStatus())) {
            return "-fx-background-color: #2f1b1b; -fx-border-color: #7b2d2d;";
        }
        if (ratio == 0) {
            return "-fx-background-color: #173126; -fx-border-color: #2f7d57;";
        }
        if (ratio < 1.0) {
            return "-fx-background-color: #3b3117; -fx-border-color: #9b7c2d;";
        }
        return "-fx-background-color: #361f28; -fx-border-color: #a44567;";
    }

    private Spinner<Double> moneySpinner(double initial) {
        Spinner<Double> spinner = new Spinner<>(0.0, 100000.0, initial, 500.0);
        spinner.getStyleClass().add("spinner");
        spinner.setEditable(true);
        return spinner;
    }

    private <S, T> TableColumn<S, T> col(String title) {
        return new TableColumn<>(title);
    }

    private TextField tf(String prompt) {
        TextField field = new TextField();
        field.setPromptText(prompt);
        field.getStyleClass().add("text-field");
        field.setPrefWidth(200);
        return field;
    }

    private Label lbl(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("text-label");
        return label;
    }

    public VBox getRoot() {
        return root;
    }
}
