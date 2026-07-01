package ui.views;

import dao.PreferenceProfileDAO;
import dao.ResidentDAO;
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
import javafx.scene.control.Spinner;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import model.PreferenceProfile;
import model.Resident;
import ui.UIHelper;

import java.time.LocalDate;
import java.util.UUID;

/**
 * ProfilesView - Manage resident preferences for room matching.
 */
public class ProfilesView {

    private final VBox root = new VBox(20);
    private final PreferenceProfileDAO profileDAO = new PreferenceProfileDAO();
    private final ResidentDAO residentDAO = new ResidentDAO();
    private final ObservableList<PreferenceProfile> data = FXCollections.observableArrayList();
    private TableView<PreferenceProfile> table;

    public ProfilesView() {
        build();
        loadData();
    }

    private void build() {
        root.setStyle("-fx-background-color: transparent;");
        UIHelper.playEntranceAnimation(root);

        HBox headerRow = new HBox(16);
        headerRow.setAlignment(Pos.CENTER_LEFT);
        VBox header = UIHelper.pageHeader("Preference Profiles", "Manage resident preferences for room matching");
        HBox.setHgrow(header, Priority.ALWAYS);

        Button btnAdd = new Button("+ Add / Update Profile");
        UIHelper.addClickEffect(btnAdd);
        btnAdd.getStyleClass().add("btn-primary");
        btnAdd.setOnAction(e -> showProfileDialog(null));
        headerRow.getChildren().addAll(header, UIHelper.spacer(), btnAdd);

        Button btnRefresh = new Button("Refresh");
        btnRefresh.getStyleClass().add("btn-ghost");
        btnRefresh.setOnAction(e -> loadData());
        HBox toolbar = UIHelper.toolbar(UIHelper.spacer(), btnRefresh);

        table = buildTable();
        VBox.setVgrow(table, Priority.ALWAYS);

        HBox editBar = new HBox(10);
        editBar.setAlignment(Pos.CENTER_LEFT);
        editBar.setStyle("-fx-background-color: #1e2035; -fx-padding: 14; -fx-background-radius: 10; "
            + "-fx-border-color: #2a2d4a; -fx-border-radius: 10; -fx-border-width: 1;");
        Label hint = new Label("Double-click a row to edit, including the new personality preference.");
        hint.getStyleClass().add("text-secondary");
        Button btnEdit = new Button("Edit Selected");
        btnEdit.getStyleClass().add("btn-ghost");
        btnEdit.setOnAction(e -> {
            PreferenceProfile selected = table.getSelectionModel().getSelectedItem();
            if (selected != null) {
                showProfileDialog(selected);
            }
        });
        editBar.getChildren().addAll(hint, UIHelper.spacer(), btnEdit);

        table.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                PreferenceProfile selected = table.getSelectionModel().getSelectedItem();
                if (selected != null) {
                    showProfileDialog(selected);
                }
            }
        });

        root.getChildren().addAll(headerRow, toolbar, table, editBar);
    }

    @SuppressWarnings("unchecked")
    private TableView<PreferenceProfile> buildTable() {
        TableView<PreferenceProfile> tv = new TableView<>(data);
        tv.getStyleClass().add("table-view");
        tv.setPlaceholder(new Label("No preference profiles yet."));
        tv.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        TableColumn<PreferenceProfile, String> colProfile = new TableColumn<>("Profile ID");
        colProfile.setCellValueFactory(new PropertyValueFactory<>("profileId"));

        TableColumn<PreferenceProfile, String> colResident = new TableColumn<>("Resident ID");
        colResident.setCellValueFactory(new PropertyValueFactory<>("residentId"));

        TableColumn<PreferenceProfile, String> colSleep = new TableColumn<>("Sleep");
        colSleep.setCellValueFactory(new PropertyValueFactory<>("sleepSchedule"));

        TableColumn<PreferenceProfile, String> colStudy = new TableColumn<>("Study");
        colStudy.setCellValueFactory(new PropertyValueFactory<>("studyHabits"));

        TableColumn<PreferenceProfile, String> colPersonality = new TableColumn<>("Personality");
        colPersonality.setCellValueFactory(new PropertyValueFactory<>("personalityType"));

        TableColumn<PreferenceProfile, Integer> colClean = new TableColumn<>("Cleanliness");
        colClean.setCellValueFactory(new PropertyValueFactory<>("cleanlinessLevel"));
        colClean.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(Integer value, boolean empty) {
                super.updateItem(value, empty);
                if (empty || value == null) {
                    setText(null);
                    return;
                }
                StringBuilder stars = new StringBuilder();
                for (int i = 0; i < 5; i++) {
                    stars.append(i < value ? "*" : "-");
                }
                setText(stars.toString());
                setStyle("-fx-text-fill: #f5a623;");
            }
        });

        TableColumn<PreferenceProfile, String> colType = new TableColumn<>("Room Pref");
        colType.setCellValueFactory(new PropertyValueFactory<>("roomTypePreference"));

        TableColumn<PreferenceProfile, Boolean> colAC = new TableColumn<>("AC");
        colAC.setCellValueFactory(new PropertyValueFactory<>("acPreference"));
        colAC.setCellFactory(c -> booleanCell());

        TableColumn<PreferenceProfile, Boolean> colFood = new TableColumn<>("Food");
        colFood.setCellValueFactory(new PropertyValueFactory<>("foodPreference"));
        colFood.setCellFactory(c -> booleanCell());

        TableColumn<PreferenceProfile, LocalDate> colDate = new TableColumn<>("Last Updated");
        colDate.setCellValueFactory(new PropertyValueFactory<>("lastUpdated"));

        tv.getColumns().addAll(colProfile, colResident, colSleep, colStudy, colPersonality, colClean, colType, colAC, colFood, colDate);
        return tv;
    }

    private TableCell<PreferenceProfile, Boolean> booleanCell() {
        return new TableCell<>() {
            @Override
            protected void updateItem(Boolean value, boolean empty) {
                super.updateItem(value, empty);
                if (empty || value == null) {
                    setText(null);
                    return;
                }
                setText(value ? "Yes" : "No");
                setStyle(value ? "-fx-text-fill: #43c98a;" : "-fx-text-fill: #8c8fa8;");
            }
        };
    }

    private void showProfileDialog(PreferenceProfile existing) {
        Dialog<PreferenceProfile> dlg = new Dialog<>();
        dlg.setTitle(existing == null ? "Add Preference Profile" : "Edit Preference Profile");
        dlg.setHeaderText((existing == null ? "Create" : "Update") + " resident preferences");

        DialogPane dp = dlg.getDialogPane();
        dp.getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        dp.setStyle("-fx-background-color: #1e2035;");

        GridPane grid = new GridPane();
        grid.setHgap(16);
        grid.setVgap(14);
        grid.setPadding(new Insets(20));

        ComboBox<Resident> resPicker = new ComboBox<>();
        try {
            resPicker.getItems().addAll(residentDAO.getAllResidents());
        } catch (Exception ignored) {}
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
        if (existing != null) {
            resPicker.getItems().stream()
                .filter(r -> r.getResidentId().equals(existing.getResidentId()))
                .findFirst()
                .ifPresent(resPicker::setValue);
        }

        ComboBox<String> sleepCombo = new ComboBox<>();
        sleepCombo.getItems().addAll("EarlyBird", "NightOwl", "Flexible");
        sleepCombo.setValue(existing != null ? existing.getSleepSchedule() : "Flexible");
        sleepCombo.getStyleClass().add("combo-box");

        ComboBox<String> studyCombo = new ComboBox<>();
        studyCombo.getItems().addAll("QuietStudy", "GroupStudy", "Flexible");
        studyCombo.setValue(existing != null ? existing.getStudyHabits() : "Flexible");
        studyCombo.getStyleClass().add("combo-box");

        ComboBox<String> personalityCombo = new ComboBox<>();
        personalityCombo.getItems().addAll(
            PreferenceProfile.PERSONALITY_INTROVERT,
            PreferenceProfile.PERSONALITY_AMBIVERT,
            PreferenceProfile.PERSONALITY_EXTROVERT
        );
        personalityCombo.setValue(existing != null ? existing.getPersonalityType() : PreferenceProfile.PERSONALITY_AMBIVERT);
        personalityCombo.getStyleClass().add("combo-box");

        Spinner<Integer> cleanSpinner = new Spinner<>(1, 5, existing != null ? existing.getCleanlinessLevel() : 3);
        cleanSpinner.getStyleClass().add("spinner");

        ComboBox<String> typeCombo = new ComboBox<>();
        typeCombo.getItems().addAll("Single", "Double", "Triple");
        typeCombo.setValue(existing != null ? existing.getRoomTypePreference() : "Double");
        typeCombo.getStyleClass().add("combo-box");

        CheckBox cbAC = new CheckBox("Prefers AC");
        CheckBox cbFood = new CheckBox("Prefers Food");
        if (existing != null) {
            cbAC.setSelected(existing.isAcPreference());
            cbFood.setSelected(existing.isFoodPreference());
        }

        grid.add(lbl("Resident"), 0, 0);            grid.add(resPicker, 1, 0);
        grid.add(lbl("Sleep Schedule"), 0, 1);      grid.add(sleepCombo, 1, 1);
        grid.add(lbl("Study Habits"), 0, 2);        grid.add(studyCombo, 1, 2);
        grid.add(lbl("Personality"), 0, 3);         grid.add(personalityCombo, 1, 3);
        grid.add(lbl("Cleanliness (1-5)"), 0, 4);   grid.add(cleanSpinner, 1, 4);
        grid.add(lbl("Room Type Pref"), 0, 5);      grid.add(typeCombo, 1, 5);
        HBox checks = new HBox(20, cbAC, cbFood);
        grid.add(lbl("Amenities"), 0, 6);           grid.add(checks, 1, 6);
        dp.setContent(grid);

        dlg.setResultConverter(button -> {
            if (button != ButtonType.OK) {
                return null;
            }
            Resident resident = resPicker.getValue();
            if (resident == null) {
                return null;
            }
            String profileId = existing != null
                ? existing.getProfileId()
                : "PP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            return new PreferenceProfile(
                profileId,
                resident.getResidentId(),
                sleepCombo.getValue(),
                studyCombo.getValue(),
                cleanSpinner.getValue(),
                typeCombo.getValue(),
                cbAC.isSelected(),
                cbFood.isSelected(),
                personalityCombo.getValue(),
                LocalDate.now()
            );
        });

        dlg.showAndWait().ifPresent(profile -> {
            boolean ok = profileDAO.saveProfile(profile);
            if (ok) {
                UIHelper.showSuccess("Saved", "Preference profile saved.");
                loadData();
            } else {
                UIHelper.showError("Failed", "Could not save profile.");
            }
        });
    }

    private void loadData() {
        data.clear();
        try {
            residentDAO.getAllResidents().forEach(resident -> {
                PreferenceProfile profile = profileDAO.findByResidentId(resident.getResidentId());
                if (profile != null) {
                    data.add(profile);
                }
            });
        } catch (Exception e) {
            UIHelper.showError("DB Error", e.getMessage());
        }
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
