package ui;

import javafx.animation.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.util.Duration;
import ui.views.*;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
public class MainLayout {

    private final BorderPane root    = new BorderPane();
    private final StackPane  content = new StackPane();
    private final ScrollPane contentScroll = new ScrollPane();
    private Button activeNavBtn;

    // Lazy-init views
    private DashboardView   dashboardView;
    private ResidentsView   residentsView;
    private RoomsView       roomsView;
    private AllocationsView allocationsView;
    private ProfilesView    profilesView;
    private FeesView        feesView;
    private PaymentsView    paymentsView;
    private ReportsView     reportsView;
    private SimulationView  simulationView;
    private AuditLogView    auditLogView;

    public MainLayout() {
        buildLayout();
    }

    private void buildLayout() {
        root.getStyleClass().add("bg-main");
        root.setTop(buildTopBar());
        root.setLeft(buildSidebar());

        content.setStyle("-fx-background-color: #0c0e1a; -fx-padding: 24;");
        content.setAlignment(Pos.TOP_LEFT);
        contentScroll.setFitToWidth(true);
        contentScroll.setFitToHeight(false);
        contentScroll.setPannable(true);
        contentScroll.setContent(content);
        contentScroll.getStyleClass().add("app-content-scroll");
        root.setCenter(contentScroll);

        showDashboard();
    }

    //  Top bar  
    private HBox buildTopBar() {
        HBox bar = new HBox();
        bar.getStyleClass().add("bg-topbar");
        bar.setPadding(new Insets(12, 24, 12, 24));
        bar.setAlignment(Pos.CENTER_RIGHT);
        bar.setSpacing(16);

        Label dateLabel = new Label(LocalDate.now()
            .format(DateTimeFormatter.ofPattern("EEEE, dd MMMM yyyy")));
        dateLabel.getStyleClass().add("text-secondary");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        // Subtle glowing dot
        Circle dot = new Circle(6, Color.web("#818cf8"));
        dot.setStyle("-fx-effect: dropshadow(gaussian, rgba(129,140,248,0.8), 8, 0.6, 0, 0);");

        Label adminName = new Label("Admin");
        adminName.getStyleClass().add("text-body");

        // Pulse the dot once on load
        ScaleTransition dotPulse = new ScaleTransition(Duration.millis(900), dot);
        dotPulse.setFromX(1.0); dotPulse.setToX(1.6);
        dotPulse.setFromY(1.0); dotPulse.setToY(1.6);
        dotPulse.setCycleCount(Animation.INDEFINITE);
        dotPulse.setAutoReverse(true);
        dotPulse.setInterpolator(Interpolator.EASE_BOTH);
        dotPulse.play();

        HBox adminBadge = new HBox(10, dot, adminName);
        adminBadge.setAlignment(Pos.CENTER);

        bar.getChildren().addAll(dateLabel, spacer, adminBadge);
        return bar;
    }

    //  Sidebar 
    private VBox buildSidebar() {
        VBox sidebar = new VBox();
        sidebar.getStyleClass().add("bg-sidebar");
        sidebar.setPadding(new Insets(0, 8, 16, 8));
        sidebar.setSpacing(2);
        sidebar.setPrefWidth(220);

        // Logo
        VBox logoBox = new VBox(2);
        logoBox.setPadding(new Insets(20, 12, 20, 12));
        Label logoText = new Label("HomeHelper");
        logoText.getStyleClass().add("nav-logo");
        Label logoSub = new Label("Hostel Management");
        logoSub.getStyleClass().add("nav-logo-sub");
        logoBox.getChildren().addAll(logoText, logoSub);

        Separator sep = new Separator();
        sep.setStyle("-fx-background-color: #2a2f52;");

        // MAIN section
        Label mainLabel = new Label("MAIN");
        mainLabel.getStyleClass().add("nav-section-label");

        Button btnDash     = navBtn("🏠  Dashboard");
        Button btnRes      = navBtn("👤  Residents");
        Button btnRooms    = navBtn("🚪  Rooms");
        Button btnAlloc    = navBtn("🔗  Allocations");
        Button btnProfiles = navBtn("⚙️  Preferences");

        // FINANCE section
        Label finLabel = new Label("FINANCE");
        finLabel.getStyleClass().add("nav-section-label");
        Button btnFees     = navBtn("📋  Fee Ledger");
        Button btnPayments = navBtn("💳  Payments");

        // TOOLS section
        Label toolsLabel = new Label("TOOLS");
        toolsLabel.getStyleClass().add("nav-section-label");
        Button btnReports = navBtn("📊  Reports");
        Button btnSim     = navBtn("🔬  Simulation");
        Button btnAudit   = navBtn("📜  Audit Log");

        // Wire actions
        btnDash.setOnAction(e     -> { setActive(btnDash);     showDashboard(); });
        btnRes.setOnAction(e      -> { setActive(btnRes);      showResidents(); });
        btnRooms.setOnAction(e    -> { setActive(btnRooms);    showRooms(); });
        btnAlloc.setOnAction(e    -> { setActive(btnAlloc);    showAllocations(); });
        btnProfiles.setOnAction(e -> { setActive(btnProfiles); showProfiles(); });
        btnFees.setOnAction(e     -> { setActive(btnFees);     showFees(); });
        btnPayments.setOnAction(e -> { setActive(btnPayments); showPayments(); });
        btnReports.setOnAction(e  -> { setActive(btnReports);  showReports(); });
        btnSim.setOnAction(e      -> { setActive(btnSim);      showSimulation(); });
        btnAudit.setOnAction(e    -> { setActive(btnAudit);    showAuditLog(); });

        setActive(btnDash);

        sidebar.getChildren().addAll(
            logoBox, sep,
            mainLabel, btnDash, btnRes, btnRooms, btnAlloc, btnProfiles,
            finLabel, btnFees, btnPayments,
            toolsLabel, btnReports, btnSim, btnAudit
        );
        return sidebar;
    }

    private Button navBtn(String text) {
        Button btn = new Button(text);
        btn.getStyleClass().add("nav-btn");
        UIHelper.addNavHoverEffect(btn);
        UIHelper.addClickEffect(btn);
        return btn;
    }

    private void setActive(Button btn) {
        if (activeNavBtn != null) {
            activeNavBtn.getStyleClass().remove("nav-btn-active");
        }
        btn.getStyleClass().add("nav-btn-active");
        activeNavBtn = btn;
    }

    //  Animated page switch 
    private void switchTo(Node incoming) {
        if (content.getChildren().isEmpty()) {
            content.getChildren().add(incoming);
            contentScroll.setVvalue(0);
            contentScroll.setHvalue(0);
            UIHelper.playEntranceAnimation(incoming);
            return;
        }

        Node outgoing = content.getChildren().get(0);
        if (outgoing == incoming) return;

        // Fade out old view
        FadeTransition fadeOut = new FadeTransition(Duration.millis(120), outgoing);
        fadeOut.setFromValue(1.0);
        fadeOut.setToValue(0.0);
        fadeOut.setInterpolator(Interpolator.EASE_IN);

        fadeOut.setOnFinished(e -> {
            content.getChildren().setAll(incoming);
            contentScroll.setVvalue(0);
            contentScroll.setHvalue(0);
            // Fade + slide up new view
            incoming.setOpacity(0);
            incoming.setTranslateY(14);

            FadeTransition fadeIn = new FadeTransition(Duration.millis(230), incoming);
            fadeIn.setFromValue(0); fadeIn.setToValue(1);
            fadeIn.setInterpolator(Interpolator.EASE_OUT);

            TranslateTransition slideIn = new TranslateTransition(Duration.millis(230), incoming);
            slideIn.setFromY(14); slideIn.setToY(0);
            slideIn.setInterpolator(Interpolator.EASE_OUT);

            new ParallelTransition(fadeIn, slideIn).play();
        });

        fadeOut.play();
    }

    //  View switchers 
    private void showDashboard() {
        if (dashboardView == null) dashboardView = new DashboardView();
        switchTo(dashboardView.getRoot());
    }
    private void showResidents() {
        if (residentsView == null) residentsView = new ResidentsView();
        switchTo(residentsView.getRoot());
    }
    private void showRooms() {
        if (roomsView == null) roomsView = new RoomsView();
        switchTo(roomsView.getRoot());
    }
    private void showAllocations() {
        if (allocationsView == null) allocationsView = new AllocationsView();
        switchTo(allocationsView.getRoot());
    }
    private void showProfiles() {
        if (profilesView == null) profilesView = new ProfilesView();
        switchTo(profilesView.getRoot());
    }
    private void showFees() {
        if (feesView == null) feesView = new FeesView();
        switchTo(feesView.getRoot());
    }
    private void showPayments() {
        if (paymentsView == null) paymentsView = new PaymentsView();
        switchTo(paymentsView.getRoot());
    }
    private void showReports() {
        if (reportsView == null) reportsView = new ReportsView();
        switchTo(reportsView.getRoot());
    }
    private void showSimulation() {
        if (simulationView == null) simulationView = new SimulationView();
        switchTo(simulationView.getRoot());
    }
    private void showAuditLog() {
        if (auditLogView == null) auditLogView = new AuditLogView();
        switchTo(auditLogView.getRoot());
    }

    public BorderPane getRoot() { return root; }
}
