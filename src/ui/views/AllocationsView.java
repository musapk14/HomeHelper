package ui.views;

import dao.AuditLogDAO;
import dao.PreferenceProfileDAO;
import dao.ResidentDAO;
import dao.RoomAllocationDAO;
import dao.RoomDAO;
import db.DatabaseConnection;
import engine.CompatibilityScorer;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import model.Resident;
import model.PreferenceProfile;
import model.Room;
import ui.UIHelper;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * AllocationsView - Allocate, transfer, and end room allocations.
 */
public class AllocationsView {

    private final VBox root = new VBox(20);
    private final RoomAllocationDAO allocDAO = new RoomAllocationDAO();
    private final ResidentDAO resDAO = new ResidentDAO();
    private final PreferenceProfileDAO profileDAO = new PreferenceProfileDAO();
    private final RoomDAO roomDAO = new RoomDAO();
    private final CompatibilityScorer scorer = new CompatibilityScorer();
    private final AuditLogDAO auditDAO = new AuditLogDAO();

    private final ObservableList<String[]> data = FXCollections.observableArrayList();
    private TableView<String[]> table;

    public AllocationsView() {
        build();
        loadData();
    }

    private void build() {
        root.setStyle("-fx-background-color: transparent;");
        root.setFillWidth(true);
        UIHelper.playEntranceAnimation(root);

        HBox headerRow = new HBox(16);
        headerRow.setAlignment(Pos.CENTER_LEFT);
        VBox header = UIHelper.pageHeader("Allocations", "Assign, transfer, or end room allocations");
        HBox.setHgrow(header, Priority.ALWAYS);

        Button btnAllocate = new Button("+ Allocate Room");
        UIHelper.addClickEffect(btnAllocate);
        btnAllocate.getStyleClass().add("btn-primary");
        btnAllocate.setOnAction(e -> showAllocateDialog());

        headerRow.getChildren().addAll(header, UIHelper.spacer(), btnAllocate);

        Button btnRefresh = new Button("Refresh");
        btnRefresh.getStyleClass().add("btn-ghost");
        btnRefresh.setOnAction(e -> loadData());
        HBox toolbar = UIHelper.toolbar(UIHelper.spacer(), btnRefresh);

        table = buildTable();
        VBox.setVgrow(table, Priority.ALWAYS);

        HBox actionBar = buildActionBar();
        root.getChildren().addAll(headerRow, toolbar, table, actionBar);
    }

    @SuppressWarnings("unchecked")
    private TableView<String[]> buildTable() {
        TableView<String[]> tv = new TableView<>(data);
        tv.getStyleClass().add("table-view");
        tv.setPlaceholder(new Label("No allocations found."));
        tv.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        String[] headers = {"Allocation ID", "Resident ID", "Resident Name", "Room ID", "Room No.", "Group Score", "Start Date", "Status"};
        for (int i = 0; i < headers.length; i++) {
            final int idx = i;
            TableColumn<String[], String> col = new TableColumn<>(headers[i]);
            col.setCellValueFactory(cd -> new javafx.beans.property.SimpleStringProperty(
                idx < cd.getValue().length ? cd.getValue()[idx] : ""));
            if (i == 7) {
                col.setCellFactory(c -> new TableCell<>() {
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
            }
            tv.getColumns().add(col);
        }
        return tv;
    }

    private HBox buildActionBar() {
        HBox bar = new HBox(10);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setStyle("-fx-background-color: #1e2035; -fx-padding: 14; -fx-background-radius: 10; "
            + "-fx-border-color: #2a2d4a; -fx-border-radius: 10; -fx-border-width: 1;");

        Label hint = new Label("Select an allocation to manage:");
        hint.getStyleClass().add("text-secondary");

        Button btnTransfer = new Button("Transfer Room");
        btnTransfer.getStyleClass().add("btn-warning");
        btnTransfer.setOnAction(e -> showTransferDialog());

        Button btnEnd = new Button("End Allocation");
        btnEnd.getStyleClass().add("btn-danger");
        btnEnd.setOnAction(e -> endAllocation());

        bar.getChildren().addAll(hint, UIHelper.spacer(), btnTransfer, btnEnd);
        return bar;
    }

    private void showAllocateDialog() {
        List<Resident> verified;
        List<Room> available;
        try {
            verified = resDAO.getAllByStatus("Verified");
            available = roomDAO.getAvailableRooms();
        } catch (Exception e) {
            UIHelper.showError("DB Error", e.getMessage());
            return;
        }

        if (verified.isEmpty()) {
            UIHelper.showError("No Residents", "No verified residents are ready for allocation.");
            return;
        }
        if (available.isEmpty()) {
            UIHelper.showError("No Rooms", "No rooms with free beds are available.");
            return;
        }

        Dialog<String[]> dlg = new Dialog<>();
        dlg.setTitle("Allocate Room");
        dlg.setHeaderText("Choose a resident, then pick from the ranked room list.");
        DialogPane dp = dlg.getDialogPane();
        dp.getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        dp.setStyle("-fx-background-color: #1e2035;");

        VBox content = new VBox(16);
        content.setPadding(new Insets(20));

        ComboBox<Resident> resPicker = new ComboBox<>();
        resPicker.getItems().addAll(verified);
        resPicker.setConverter(new StringConverter<>() {
            @Override
            public String toString(Resident resident) {
                return resident == null ? "" : resident.getResidentId() + " - " + resident.getName();
            }

            @Override
            public Resident fromString(String string) {
                return null;
            }
        });
        resPicker.getStyleClass().add("combo-box");
        resPicker.setMaxWidth(Double.MAX_VALUE);

        TextField fAllocId = new TextField();
        fAllocId.setPromptText("Allocation ID (auto-generated if blank)");
        fAllocId.getStyleClass().add("text-field");

        ListView<String> roomList = new ListView<>();
        roomList.setPrefHeight(220);
        Label scoreHint = new Label("Ranking is based on the total combined score of everyone who would share the room.");
        scoreHint.getStyleClass().add("text-secondary");

        Label preferencesLabel = new Label("Select a resident to view their preferences.");
        preferencesLabel.getStyleClass().add("text-secondary");
        preferencesLabel.setWrapText(true);

        Label detailLabel = new Label("Select a resident to generate ranked rooms.");
        detailLabel.getStyleClass().add("text-secondary");
        detailLabel.setWrapText(true);

        Map<String, CompatibilityScorer.ScoredRoom> rankedMap = new LinkedHashMap<>();

        Runnable refreshRankings = () -> {
            roomList.getItems().clear();
            rankedMap.clear();
            Resident resident = resPicker.getValue();
            if (resident == null) {
                preferencesLabel.setText("Select a resident to view their preferences.");
                detailLabel.setText("Select a resident to generate ranked rooms.");
                return;
            }

            PreferenceProfile profile = profileDAO.findByResidentId(resident.getResidentId());
            if (profile != null) {
                preferencesLabel.setText(String.format(
                    "Preferences: Sleep %s | Study %s | Personality %s | Cleanliness %d/5 | Room %s | AC %s | Food %s",
                    profile.getSleepSchedule(),
                    profile.getStudyHabits(),
                    profile.getPersonalityType(),
                    profile.getCleanlinessLevel(),
                    profile.getRoomTypePreference(),
                    profile.isAcPreference() ? "Yes" : "No",
                    profile.isFoodPreference() ? "Yes" : "No"
                ));
            } else {
                preferencesLabel.setText("This resident does not have a saved preference profile yet.");
            }

            List<CompatibilityScorer.ScoredRoom> ranked = scorer.rankRooms(resident.getResidentId(), available);
            if (ranked.isEmpty()) {
                detailLabel.setText("This resident needs a preference profile before room ranking can run.");
                return;
            }

            for (CompatibilityScorer.ScoredRoom scoredRoom : ranked) {
                Room room = scoredRoom.getRoom();
                String item = String.format(
                    "%s | Room %s | %s | score %.1f | avg %.1f | after move %d/%d",
                    room.getRoomId(),
                    room.getRoomNumber(),
                    room.getType(),
                    scoredRoom.getScore(),
                    scoredRoom.getAverageScore(),
                    scoredRoom.getResultingOccupancy(),
                    room.getMaxCapacity()
                );
                roomList.getItems().add(item);
                rankedMap.put(item, scoredRoom);
            }
            detailLabel.setText("Top rooms are the ones that maximize the combined preference score for the full roommate group.");
        };

        resPicker.setOnAction(e -> refreshRankings.run());
        roomList.getSelectionModel().selectedItemProperty().addListener((obs, oldValue, selected) -> {
            CompatibilityScorer.ScoredRoom scoredRoom = rankedMap.get(selected);
            if (scoredRoom == null) {
                return;
            }
            Room room = scoredRoom.getRoom();
            detailLabel.setText(String.format(
                "Room %s (%s, floor %d) would end up at %d/%d occupancy. Total group score %.1f and average per resident %.1f.",
                room.getRoomNumber(),
                room.getType(),
                room.getFloor(),
                scoredRoom.getResultingOccupancy(),
                room.getMaxCapacity(),
                scoredRoom.getScore(),
                scoredRoom.getAverageScore()
            ));
        });

        content.getChildren().addAll(
            UIHelper.formField("Verified Resident", resPicker),
            UIHelper.formField("Allocation ID", fAllocId),
            preferencesLabel,
            scoreHint,
            roomList,
            detailLabel
        );
        dp.setContent(content);

        dlg.setResultConverter(b -> {
            if (b != ButtonType.OK) {
                return null;
            }
            Resident resident = resPicker.getValue();
            String selected = roomList.getSelectionModel().getSelectedItem();
            CompatibilityScorer.ScoredRoom scoredRoom = rankedMap.get(selected);
            if (resident == null || scoredRoom == null) {
                return null;
            }
            String allocationId = fAllocId.getText().isBlank()
                ? "AL-" + System.currentTimeMillis()
                : fAllocId.getText().trim();
            return new String[] {
                allocationId,
                resident.getResidentId(),
                scoredRoom.getRoom().getRoomId(),
                String.valueOf(scoredRoom.getScore())
            };
        });

        dlg.showAndWait().ifPresent(arr -> {
            if (arr == null) {
                UIHelper.showError("Incomplete", "Choose both a resident and a ranked room.");
                return;
            }
            boolean ok = allocDAO.createAllocation(arr[0], arr[1], arr[2], Double.parseDouble(arr[3]));
            if (ok) {
                auditDAO.log("ROOM_ALLOCATED", "RoomAllocation", arr[0], "ADMIN",
                    "{\"resident\":\"" + arr[1] + "\",\"room\":\"" + arr[2] + "\"}");
                UIHelper.showSuccess("Allocated", "Room allocated successfully.");
                loadData();
            } else {
                UIHelper.showError("Failed", "Allocation failed. Check room availability and resident readiness.");
            }
        });
    }

    private void showTransferDialog() {
        String[] selectedAllocation = table.getSelectionModel().getSelectedItem();
        if (selectedAllocation == null) {
            UIHelper.showError("No Selection", "Select an allocation first.");
            return;
        }
        if (!"Active".equals(selectedAllocation[7])) {
            UIHelper.showError("Invalid Selection", "Only active allocations can be transferred.");
            return;
        }

        Resident resident = resDAO.findById(selectedAllocation[1]);
        if (resident == null) {
            UIHelper.showError("Missing Resident", "The selected allocation no longer has a valid resident.");
            return;
        }

        List<Room> available;
        try {
            available = roomDAO.getAvailableRooms().stream()
                .filter(room -> !room.getRoomId().equals(selectedAllocation[3]))
                .toList();
        } catch (Exception e) {
            UIHelper.showError("DB Error", e.getMessage());
            return;
        }

        if (available.isEmpty()) {
            UIHelper.showError("No Rooms", "No alternative rooms are currently available.");
            return;
        }

        Dialog<String[]> dlg = new Dialog<>();
        dlg.setTitle("Transfer Resident");
        dlg.setHeaderText("Transfer " + selectedAllocation[2] + " using the same compatibility ranking flow.");
        DialogPane dp = dlg.getDialogPane();
        dp.getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        dp.setStyle("-fx-background-color: #1e2035;");

        VBox content = new VBox(16);
        content.setPadding(new Insets(20));

        TextField fNewAllocId = new TextField();
        fNewAllocId.setPromptText("New Allocation ID (auto-generated if blank)");
        fNewAllocId.getStyleClass().add("text-field");

        ListView<String> roomList = new ListView<>();
        roomList.setPrefHeight(220);
        Label detailLabel = new Label("Transfer options are ranked by the total combined group score after the move.");
        detailLabel.getStyleClass().add("text-secondary");
        detailLabel.setWrapText(true);

        Map<String, CompatibilityScorer.ScoredRoom> rankedMap = new LinkedHashMap<>();
        List<CompatibilityScorer.ScoredRoom> ranked = scorer.rankRooms(resident.getResidentId(), available);
        for (CompatibilityScorer.ScoredRoom scoredRoom : ranked) {
            Room room = scoredRoom.getRoom();
            String item = String.format(
                "%s | Room %s | %s | score %.1f | avg %.1f | after move %d/%d",
                room.getRoomId(),
                room.getRoomNumber(),
                room.getType(),
                scoredRoom.getScore(),
                scoredRoom.getAverageScore(),
                scoredRoom.getResultingOccupancy(),
                room.getMaxCapacity()
            );
            roomList.getItems().add(item);
            rankedMap.put(item, scoredRoom);
        }

        roomList.getSelectionModel().selectedItemProperty().addListener((obs, oldValue, selected) -> {
            CompatibilityScorer.ScoredRoom scoredRoom = rankedMap.get(selected);
            if (scoredRoom == null) {
                return;
            }
            Room room = scoredRoom.getRoom();
            detailLabel.setText(String.format(
                "Move %s from room %s to room %s. Resulting room score %.1f, average %.1f, occupancy %d/%d.",
                resident.getName(),
                selectedAllocation[4],
                room.getRoomNumber(),
                scoredRoom.getScore(),
                scoredRoom.getAverageScore(),
                scoredRoom.getResultingOccupancy(),
                room.getMaxCapacity()
            ));
        });

        content.getChildren().addAll(
            new Label("Current room: " + selectedAllocation[4]),
            UIHelper.formField("New Allocation ID", fNewAllocId),
            roomList,
            detailLabel
        );
        dp.setContent(content);

        dlg.setResultConverter(b -> {
            if (b != ButtonType.OK) {
                return null;
            }
            String selected = roomList.getSelectionModel().getSelectedItem();
            CompatibilityScorer.ScoredRoom scoredRoom = rankedMap.get(selected);
            if (scoredRoom == null) {
                return null;
            }
            String newAllocationId = fNewAllocId.getText().isBlank()
                ? "AL-" + System.currentTimeMillis()
                : fNewAllocId.getText().trim();
            return new String[] {
                scoredRoom.getRoom().getRoomId(),
                newAllocationId,
                String.valueOf(scoredRoom.getScore())
            };
        });

        dlg.showAndWait().ifPresent(arr -> {
            if (arr == null) {
                UIHelper.showError("Incomplete", "Select a destination room first.");
                return;
            }
            boolean ok = allocDAO.transferResident(
                selectedAllocation[0],
                selectedAllocation[3],
                arr[1],
                selectedAllocation[1],
                arr[0],
                Double.parseDouble(arr[2])
            );
            if (ok) {
                UIHelper.showSuccess("Transferred", resident.getName() + " was moved successfully.");
                loadData();
            } else {
                UIHelper.showError("Failed", "Transfer failed.");
            }
        });
    }

    private void endAllocation() {
        String[] selectedAllocation = table.getSelectionModel().getSelectedItem();
        if (selectedAllocation == null) {
            UIHelper.showError("No Selection", "Select an allocation first.");
            return;
        }
        if (!UIHelper.confirm("End Allocation", "End allocation for " + selectedAllocation[2] + "?")) {
            return;
        }

        try {
            Connection conn = DatabaseConnection.getInstance().getConnection();
            try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE RoomAllocation SET status='Ended', endDate=? WHERE allocationId=?")) {
                ps.setDate(1, java.sql.Date.valueOf(LocalDate.now()));
                ps.setString(2, selectedAllocation[0]);
                int rows = ps.executeUpdate();
                if (rows > 0) {
                    roomDAO.decrementOccupancy(selectedAllocation[3]);
                    auditDAO.log("ALLOCATION_ENDED", "RoomAllocation", selectedAllocation[0], "ADMIN", null);
                    UIHelper.showSuccess("Ended", "Allocation ended and room freed.");
                    loadData();
                } else {
                    UIHelper.showError("Failed", "Could not end allocation.");
                }
            }
        } catch (Exception e) {
            UIHelper.showError("Error", e.getMessage());
        }
    }

    private void loadData() {
        data.clear();
        try {
            Connection conn = DatabaseConnection.getInstance().getConnection();
            String sql = "SELECT ra.allocationId, ra.residentId, r.name, ra.roomId, rm.roomNumber, "
                + "ra.compatibilityScore, ra.startDate, ra.status "
                + "FROM RoomAllocation ra "
                + "JOIN Resident r ON ra.residentId = r.residentId "
                + "JOIN Room rm ON ra.roomId = rm.roomId "
                + "ORDER BY ra.startDate DESC";

            try (PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    data.add(new String[] {
                        rs.getString("allocationId"),
                        rs.getString("residentId"),
                        rs.getString("name"),
                        rs.getString("roomId"),
                        rs.getString("roomNumber"),
                        String.format("%.1f", rs.getDouble("compatibilityScore")),
                        rs.getString("startDate"),
                        rs.getString("status")
                    });
                }
            }
        } catch (Exception e) {
            UIHelper.showError("DB Error", e.getMessage());
        }
    }

    public VBox getRoot() {
        return root;
    }
}
