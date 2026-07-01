package ui.views;

import engine.ReportGenerator;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import ui.UIHelper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * ReportsView – UC-08 Generate Financial and Occupancy Reports.
 */
public class ReportsView {

    private final VBox root = new VBox(20);
    private final ReportGenerator reportGen = new ReportGenerator();

    public ReportsView() {
        build();
    }

    private void build() {
        root.setStyle("-fx-background-color: transparent;");
        UIHelper.playEntranceAnimation(root);

        VBox header = UIHelper.pageHeader("Reports",
            "UC-08 — Generate financial and occupancy reports");

        HBox mainRow = new HBox(20);
        VBox.setVgrow(mainRow, Priority.ALWAYS);

        mainRow.getChildren().addAll(buildFinancialCard(), buildOccupancyCard(), buildViewerCard());
        root.getChildren().addAll(header, mainRow);
    }

    // ── Financial Report Card ─────────────────────────────────────
    private VBox buildFinancialCard() {
        VBox card = UIHelper.card();
        card.setPrefWidth(280);

        Label title = new Label("📊  Financial Report");
        title.getStyleClass().add("text-subheading");

        Label desc = new Label("Generates a .txt financial summary for a billing period, including all ledger totals, payments, and outstanding balances.");
        desc.getStyleClass().add("text-secondary");
        desc.setWrapText(true);

        // Period picker
        ComboBox<String> periodPicker = new ComboBox<>();
        LocalDate d = LocalDate.now();
        for (int i = -3; i <= 3; i++) {
            LocalDate m = d.plusMonths(i);
            periodPicker.getItems().add(m.format(DateTimeFormatter.ofPattern("MMM-yyyy")));
        }
        periodPicker.setValue(d.format(DateTimeFormatter.ofPattern("MMM-yyyy")));
        periodPicker.getStyleClass().add("combo-box");
        periodPicker.setMaxWidth(Double.MAX_VALUE);

        TextField fAdmin = new TextField("ADMIN");
        fAdmin.getStyleClass().add("text-field");

        TextArea resultArea = new TextArea();
        resultArea.setEditable(false);
        resultArea.setPrefHeight(120);
        resultArea.getStyleClass().add("text-area");
        resultArea.setWrapText(true);
        VBox.setVgrow(resultArea, Priority.ALWAYS);

        Button btnGenerate = new Button("⚡  Generate Financial Report");
        UIHelper.addClickEffect(btnGenerate);
        btnGenerate.getStyleClass().add("btn-primary");
        btnGenerate.setMaxWidth(Double.MAX_VALUE);
        btnGenerate.setOnAction(e -> {
            String period  = periodPicker.getValue();
            String adminId = fAdmin.getText().trim();
            boolean ok = reportGen.generateFinancialReport(period, adminId.isBlank() ? "ADMIN" : adminId);
            if (ok) {
                String filename = financialReportFilename(period);
                resultArea.setText("✅ Report generated!\nFile: " + filename + "\n\nClick 'View Report' on the right to read the output.");
            } else {
                resultArea.setText("❌ Report generation failed.\nNo data found for period: " + period);
            }
        });

        card.getChildren().addAll(title, desc,
            UIHelper.formField("Billing Period", periodPicker),
            UIHelper.formField("Admin ID", fAdmin),
            btnGenerate, resultArea);
        return card;
    }

    // ── Occupancy Report Card ─────────────────────────────────────
    private VBox buildOccupancyCard() {
        VBox card = UIHelper.card();
        card.setPrefWidth(280);

        Label title = new Label("🏠  Occupancy Report");
        title.getStyleClass().add("text-subheading");

        Label desc = new Label("Generates a .txt occupancy report covering all rooms — their type, capacity, current occupancy, and residents allocated.");
        desc.getStyleClass().add("text-secondary");
        desc.setWrapText(true);

        TextField fAdmin = new TextField("ADMIN");
        fAdmin.getStyleClass().add("text-field");

        TextArea resultArea = new TextArea();
        resultArea.setEditable(false);
        resultArea.setPrefHeight(120);
        resultArea.getStyleClass().add("text-area");
        resultArea.setWrapText(true);
        VBox.setVgrow(resultArea, Priority.ALWAYS);

        Button btnGenerate = new Button("⚡  Generate Occupancy Report");
        UIHelper.addClickEffect(btnGenerate);
        btnGenerate.getStyleClass().add("btn-primary");
        btnGenerate.setMaxWidth(Double.MAX_VALUE);
        btnGenerate.setOnAction(e -> {
            String adminId = fAdmin.getText().trim();
            boolean ok = reportGen.generateOccupancyReport(adminId.isBlank() ? "ADMIN" : adminId);
            if (ok) {
                resultArea.setText("✅ Report generated!\nFile: occupancy_report.txt\n\nClick 'View Report' on the right to read the output.");
            } else {
                resultArea.setText("❌ Occupancy report failed. Check DB connection.");
            }
        });

        card.getChildren().addAll(title, desc,
            UIHelper.formField("Admin ID", fAdmin),
            btnGenerate, resultArea);
        return card;
    }

    // ── Report Viewer Card ────────────────────────────────────────
    private VBox buildViewerCard() {
        VBox card = UIHelper.card();
        HBox.setHgrow(card, Priority.ALWAYS);

        Label title = new Label("📄  Report Viewer");
        title.getStyleClass().add("text-subheading");

        Label hint = new Label("View a generated report file:");
        hint.getStyleClass().add("text-secondary");

        HBox btnRow = new HBox(10);
        Button btnFinancial  = new Button("📊  Open Financial");
        Button btnOccupancy  = new Button("🏠  Open Occupancy");
        btnFinancial.getStyleClass().add("btn-ghost");
        btnOccupancy.getStyleClass().add("btn-ghost");

        // Period selector for financial report filename
        ComboBox<String> periodPicker = new ComboBox<>();
        LocalDate d = LocalDate.now();
        for (int i = -3; i <= 3; i++) {
            LocalDate m = d.plusMonths(i);
            periodPicker.getItems().add(m.format(DateTimeFormatter.ofPattern("MMM-yyyy")));
        }
        periodPicker.setValue(d.format(DateTimeFormatter.ofPattern("MMM-yyyy")));
        periodPicker.getStyleClass().add("combo-box");
        periodPicker.setPrefWidth(140);

        btnRow.getChildren().addAll(periodPicker, btnFinancial, btnOccupancy);

        TextArea viewer = new TextArea();
        viewer.setEditable(false);
        viewer.getStyleClass().add("text-area");
        viewer.setWrapText(true);
        viewer.setStyle("-fx-font-family: 'Consolas', 'Courier New', monospace; -fx-font-size: 12px;");
        VBox.setVgrow(viewer, Priority.ALWAYS);
        viewer.setText("Select a report file above to view its contents here.");

        btnFinancial.setOnAction(e -> {
            String period = periodPicker.getValue();
            String fname  = financialReportFilename(period);
            viewer.setText(readFile(fname));
        });

        btnOccupancy.setOnAction(e -> viewer.setText(readFile("occupancy_report.txt")));

        card.getChildren().addAll(title, hint, btnRow, viewer);
        return card;
    }

    private String readFile(String filename) {
        // Try project root first, then current dir
        String[] paths = {filename, "project/" + filename, "../" + filename};
        for (String p : paths) {
            Path path = Paths.get(p);
            if (Files.exists(path)) {
                try {
                    return Files.readString(path);
                } catch (IOException e) {
                    return "Error reading file: " + e.getMessage();
                }
            }
        }
        return "File not found: " + filename + "\n\nGenerate the report first, then open it here.";
    }

    private String financialReportFilename(String period) {
        return "financial_report_" + period.replace("-", "") + ".txt";
    }

    public VBox getRoot() { return root; }
}
