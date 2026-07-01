package ui.views;

import dao.AuditLogDAO;
import dao.PaymentDAO;
import db.DatabaseConnection;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import model.Payment;
import ui.UIHelper;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.UUID;

/**
 * PaymentsView - Record payments and view payment history per ledger.
 */
public class PaymentsView {

    private final VBox root = new VBox(20);
    private final PaymentDAO paymentDAO = new PaymentDAO();
    private final AuditLogDAO auditDAO = new AuditLogDAO();

    private final ObservableList<String[]> ledgerData = FXCollections.observableArrayList();
    private final ObservableList<Payment> paymentData = FXCollections.observableArrayList();

    private TableView<String[]> ledgerTable;
    private TableView<Payment> paymentTable;
    private Label balanceLabel;

    public PaymentsView() {
        build();
        loadLedgers();
    }

    private void build() {
        root.setStyle("-fx-background-color: transparent;");
        UIHelper.playEntranceAnimation(root);

        VBox header = UIHelper.pageHeader("Payments", "Record payments and review each ledger's payment history");

        HBox mainRow = new HBox(20);
        VBox.setVgrow(mainRow, Priority.ALWAYS);
        mainRow.getChildren().addAll(buildLedgerPanel(), buildPaymentPanel());

        root.getChildren().addAll(header, mainRow);
    }

    @SuppressWarnings("unchecked")
    private VBox buildLedgerPanel() {
        VBox panel = UIHelper.card();
        panel.setPrefWidth(480);
        HBox.setHgrow(panel, Priority.SOMETIMES);

        Label title = new Label("Fee Ledgers");
        title.getStyleClass().add("text-subheading");

        Button btnRefresh = new Button("Refresh");
        btnRefresh.getStyleClass().add("btn-ghost");
        btnRefresh.setOnAction(e -> loadLedgers());

        HBox tbar = UIHelper.toolbar(title, UIHelper.spacer(), btnRefresh);

        ledgerTable = new TableView<>(ledgerData);
        ledgerTable.getStyleClass().add("table-view");
        ledgerTable.setPlaceholder(new Label("No ledgers."));
        ledgerTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        VBox.setVgrow(ledgerTable, Priority.ALWAYS);

        String[] headers = {"Ledger ID", "Name", "Period", "Total", "Balance", "Status"};
        for (int i = 0; i < headers.length; i++) {
            final int idx = i;
            TableColumn<String[], String> col = new TableColumn<>(headers[i]);
            col.setCellValueFactory(cd -> new javafx.beans.property.SimpleStringProperty(
                idx < cd.getValue().length ? cd.getValue()[idx] : ""));
            if (i == 5) {
                col.setCellFactory(c -> new javafx.scene.control.TableCell<>() {
                    @Override
                    protected void updateItem(String status, boolean empty) {
                        super.updateItem(status, empty);
                        if (empty || status == null) {
                            setGraphic(null);
                            return;
                        }
                        setGraphic(UIHelper.statusBadge(status.toLowerCase()));
                    }
                });
            }
            ledgerTable.getColumns().add(col);
        }

        ledgerTable.getSelectionModel().selectedItemProperty().addListener((obs, oldValue, selected) -> {
            if (selected != null) {
                refreshLedgerDetails(selected[0]);
            }
        });

        panel.getChildren().addAll(tbar, ledgerTable);
        return panel;
    }

    private VBox buildPaymentPanel() {
        VBox panel = new VBox(16);
        HBox.setHgrow(panel, Priority.ALWAYS);

        balanceLabel = new Label("Select a ledger to see balance and payment history");
        balanceLabel.getStyleClass().add("text-secondary");

        VBox formCard = UIHelper.card();
        Label formTitle = new Label("Record Payment");
        formTitle.getStyleClass().add("text-subheading");

        TextField fLedgerId = new TextField();
        fLedgerId.setPromptText("Ledger ID (auto-filled on selection)");
        fLedgerId.getStyleClass().add("text-field");

        ledgerTable.getSelectionModel().selectedItemProperty().addListener((obs, oldValue, selected) -> {
            if (selected != null) {
                fLedgerId.setText(selected[0]);
            }
        });

        TextField fAmount = new TextField();
        fAmount.setPromptText("Amount in PKR");
        fAmount.getStyleClass().add("text-field");

        ComboBox<String> methodCombo = new ComboBox<>();
        methodCombo.getItems().addAll("Cash", "BankTransfer", "Online");
        methodCombo.setValue("Cash");
        methodCombo.getStyleClass().add("combo-box");

        TextField fRef = new TextField();
        fRef.setPromptText("Reference number (must be unique)");
        fRef.getStyleClass().add("text-field");

        DatePicker fDate = new DatePicker(LocalDate.now());
        fDate.setStyle("-fx-background-color: #161726; -fx-border-color: #2a2d4a; -fx-border-radius: 8; -fx-background-radius: 8;");

        TextArea receiptArea = new TextArea();
        receiptArea.setEditable(false);
        receiptArea.setPrefHeight(110);
        receiptArea.getStyleClass().add("text-area");
        receiptArea.setWrapText(true);

        Button btnRecord = new Button("Record Payment");
        UIHelper.addClickEffect(btnRecord);
        btnRecord.getStyleClass().add("btn-primary");
        btnRecord.setMaxWidth(Double.MAX_VALUE);
        btnRecord.setOnAction(e -> {
            String ledgerId = fLedgerId.getText().trim();
            String refNum = fRef.getText().trim();
            if (ledgerId.isBlank() || fAmount.getText().isBlank() || refNum.isBlank()) {
                UIHelper.showError("Validation", "Ledger ID, amount and reference are required.");
                return;
            }

            double amount;
            try {
                amount = Double.parseDouble(fAmount.getText().trim());
            } catch (NumberFormatException ex) {
                UIHelper.showError("Validation", "Amount must be a number.");
                return;
            }

            String payId = "PAY-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            Payment payment = new Payment(payId, ledgerId, amount, fDate.getValue(), methodCombo.getValue(), refNum);

            String receipt = paymentDAO.recordPayment(payment);
            if (receipt == null) {
                receiptArea.setText("Payment failed.\nPossible reasons:\n- Duplicate reference number\n- Amount <= 0\n- Ledger not found");
                return;
            }

            receiptArea.setText(receipt);
            auditDAO.log("PAYMENT_RECORDED", "Payment", payId, "ADMIN",
                "{\"ledger\":\"" + ledgerId + "\",\"amount\":" + amount + "}");

            loadLedgers(ledgerId);
            refreshLedgerDetails(ledgerId);
        });

        formCard.getChildren().addAll(
            formTitle,
            UIHelper.formField("Ledger ID", fLedgerId),
            UIHelper.formField("Amount (PKR)", fAmount),
            UIHelper.formField("Payment Method", methodCombo),
            UIHelper.formField("Reference Number", fRef),
            UIHelper.formField("Payment Date", fDate),
            btnRecord,
            receiptArea
        );

        VBox historyCard = UIHelper.card();
        VBox.setVgrow(historyCard, Priority.ALWAYS);

        Label historyTitle = new Label("Payment History");
        historyTitle.getStyleClass().add("text-subheading");

        paymentTable = buildPaymentTable();
        VBox.setVgrow(paymentTable, Priority.ALWAYS);
        historyCard.getChildren().addAll(historyTitle, paymentTable);

        panel.getChildren().addAll(balanceLabel, formCard, historyCard);
        return panel;
    }

    @SuppressWarnings("unchecked")
    private TableView<Payment> buildPaymentTable() {
        TableView<Payment> tv = new TableView<>(paymentData);
        tv.getStyleClass().add("table-view");
        tv.setPlaceholder(new Label("Select a ledger to view payment history."));
        tv.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        TableColumn<Payment, String> c1 = new TableColumn<>("Payment ID");
        c1.setCellValueFactory(cd -> new javafx.beans.property.SimpleStringProperty(cd.getValue().getPaymentId()));

        TableColumn<Payment, String> c2 = new TableColumn<>("Amount (PKR)");
        c2.setCellValueFactory(cd -> new javafx.beans.property.SimpleStringProperty(
            String.format("%.2f", cd.getValue().getAmount())));

        TableColumn<Payment, String> c3 = new TableColumn<>("Date");
        c3.setCellValueFactory(cd -> new javafx.beans.property.SimpleStringProperty(
            cd.getValue().getPaymentDate() == null ? "" : cd.getValue().getPaymentDate().toString()));

        TableColumn<Payment, String> c4 = new TableColumn<>("Method");
        c4.setCellValueFactory(cd -> new javafx.beans.property.SimpleStringProperty(cd.getValue().getMethod()));

        TableColumn<Payment, String> c5 = new TableColumn<>("Reference");
        c5.setCellValueFactory(cd -> new javafx.beans.property.SimpleStringProperty(cd.getValue().getReferenceNumber()));

        tv.getColumns().addAll(c1, c2, c3, c4, c5);
        return tv;
    }

    private void loadPaymentsForLedger(String ledgerId) {
        paymentData.clear();
        try {
            paymentData.addAll(paymentDAO.getPaymentsByLedger(ledgerId));
        } catch (Exception e) {
            UIHelper.showError("DB Error", e.getMessage());
        }
    }

    private void refreshLedgerDetails(String ledgerId) {
        loadPaymentsForLedger(ledgerId);
        double balance = paymentDAO.getLedgerBalance(ledgerId);
        balanceLabel.setText("Outstanding Balance: PKR " + String.format("%.2f", balance));
        balanceLabel.setStyle("-fx-text-fill: " + (balance <= 0 ? "#43c98a" : "#f5a623")
            + "; -fx-font-size: 14px; -fx-font-weight: bold;");
    }

    private void loadLedgers() {
        loadLedgers(getSelectedLedgerId());
    }

    private void loadLedgers(String preferredLedgerId) {
        ledgerData.clear();
        try {
            Connection conn = DatabaseConnection.getInstance().getConnection();
            String sql = "SELECT fl.ledgerId, r.name, fl.billingPeriod, fl.totalAmount, fl.status "
                + "FROM FeeLedger fl "
                + "JOIN Resident r ON fl.residentId = r.residentId "
                + "ORDER BY fl.billingPeriod DESC, r.name";

            try (PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String ledgerId = rs.getString("ledgerId");
                    double total = rs.getDouble("totalAmount");
                    double balance = paymentDAO.getLedgerBalance(ledgerId);
                    ledgerData.add(new String[] {
                        ledgerId,
                        rs.getString("name"),
                        rs.getString("billingPeriod"),
                        String.format("%.2f", total),
                        String.format("%.2f", balance),
                        rs.getString("status")
                    });
                }
            }
        } catch (Exception e) {
            UIHelper.showError("DB Error", e.getMessage());
        }

        if (ledgerData.isEmpty()) {
            paymentData.clear();
            balanceLabel.setText("No ledgers available");
            balanceLabel.setStyle("-fx-text-fill: #94a3b8; -fx-font-size: 13px;");
            return;
        }

        selectLedger(preferredLedgerId != null ? preferredLedgerId : ledgerData.get(0)[0]);
    }

    private void selectLedger(String ledgerId) {
        if (ledgerId == null) {
            return;
        }
        for (String[] row : ledgerData) {
            if (ledgerId.equals(row[0])) {
                ledgerTable.getSelectionModel().select(row);
                ledgerTable.scrollTo(row);
                return;
            }
        }
    }

    private String getSelectedLedgerId() {
        String[] selected = ledgerTable == null ? null : ledgerTable.getSelectionModel().getSelectedItem();
        return selected == null ? null : selected[0];
    }

    public VBox getRoot() {
        return root;
    }
}
