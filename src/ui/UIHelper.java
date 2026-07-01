package ui;

import javafx.animation.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.Duration;
public class UIHelper {

    //  Page header 
    public static VBox pageHeader(String title, String subtitle) {
        VBox box = new VBox(4);
        box.getStyleClass().add("section-header");
        Label t = new Label(title);
        t.getStyleClass().add("text-heading");
        box.getChildren().add(t);
        if (subtitle != null) {
            Label s = new Label(subtitle);
            s.getStyleClass().add("text-secondary");
            box.getChildren().add(s);
        }
        return box;
    }

    //  Card container 
    public static VBox card(String... styleExtras) {
        VBox card = new VBox(12);
        card.getStyleClass().add("bg-card");
        card.setPadding(new Insets(20));
        for (String s : styleExtras) card.setStyle(card.getStyle() + s);
        return card;
    }

    //  Form field with label 
    public static VBox formField(String labelText, Node control) {
        VBox box = new VBox(5);
        Label lbl = new Label(labelText);
        lbl.getStyleClass().add("text-label");
        box.getChildren().addAll(lbl, control);
        return box;
    }

    //  Toolbar row 
    public static HBox toolbar(Node... nodes) {
        HBox bar = new HBox(10);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getChildren().addAll(nodes);
        return bar;
    }

    //  Spacer 
    public static Region spacer() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
    }

    //  Status badge 
    public static Label statusBadge(String status) {
        Label lbl = new Label(status);
        String cls = switch (status.toLowerCase()) {
            case "pending"      -> "badge-pending";
            case "verified"     -> "badge-verified";
            case "flagged"      -> "badge-flagged";
            case "suspended"    -> "badge-suspended";
            case "checkedout"   -> "badge-checkedout";
            case "available"    -> "badge-available";
            case "occupied"     -> "badge-occupied";
            case "maintenance"  -> "badge-maintenance";
            case "restricted"   -> "badge-restricted";
            case "paid"         -> "badge-paid";
            case "partial"      -> "badge-partial";
            case "unpaid"       -> "badge-unpaid";
            default             -> "badge-pending";
        };
        lbl.getStyleClass().add(cls);
        return lbl;
    }

    //  Alert helpers 
    public static void showSuccess(String title, String msg) {
        Alert a = new Alert(Alert.AlertType.INFORMATION);
        styleAlert(a);
        a.setTitle(title); a.setHeaderText(null); a.setContentText(msg);
        a.showAndWait();
    }
    public static void showError(String title, String msg) {
        Alert a = new Alert(Alert.AlertType.ERROR);
        styleAlert(a);
        a.setTitle(title); a.setHeaderText(null); a.setContentText(msg);
        a.showAndWait();
    }
    public static boolean confirm(String title, String msg) {
        Alert a = new Alert(Alert.AlertType.CONFIRMATION);
        styleAlert(a);
        a.setTitle(title); a.setHeaderText(null); a.setContentText(msg);
        a.getButtonTypes().setAll(ButtonType.YES, ButtonType.CANCEL);
        return a.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.YES;
    }
    private static void styleAlert(Alert a) {
        a.getDialogPane().setStyle("-fx-background-color: #181b2e; -fx-border-color: #2a2f52;");
    }

    //  Stat card 
    public static VBox statCard(String value, String label, String iconStyle) {
        VBox card = new VBox(8);
        card.getStyleClass().add("stat-card");
        card.setAlignment(Pos.TOP_LEFT);
        Label val = new Label(value); val.getStyleClass().add("stat-value");
        Label lbl = new Label(label); lbl.getStyleClass().add("stat-label");
        card.getChildren().addAll(val, lbl);
        addCardHoverEffect(card);
        return card;
    }
    //  ANIMATION HELPERS
    public static void playEntranceAnimation(Node node) {
        node.setOpacity(0);
        node.setTranslateY(18);

        FadeTransition fade = new FadeTransition(Duration.millis(260), node);
        fade.setFromValue(0);
        fade.setToValue(1);
        fade.setInterpolator(Interpolator.EASE_OUT);

        TranslateTransition slide = new TranslateTransition(Duration.millis(260), node);
        slide.setFromY(18);
        slide.setToY(0);
        slide.setInterpolator(Interpolator.EASE_OUT);

        ParallelTransition pt = new ParallelTransition(fade, slide);
        pt.play();
    }
    public static void playPulseAnimation(Node node, int delayMs) {
        node.setOpacity(0);
        node.setScaleX(0.92);
        node.setScaleY(0.92);

        PauseTransition pause = new PauseTransition(Duration.millis(delayMs));
        pause.setOnFinished(e -> {
            FadeTransition fade = new FadeTransition(Duration.millis(200), node);
            fade.setFromValue(0); fade.setToValue(1);
            fade.setInterpolator(Interpolator.EASE_OUT);

            ScaleTransition scale = new ScaleTransition(Duration.millis(220), node);
            scale.setFromX(0.92); scale.setToX(1.0);
            scale.setFromY(0.92); scale.setToY(1.0);
            scale.setInterpolator(Interpolator.EASE_OUT);

            new ParallelTransition(fade, scale).play();
        });
        pause.play();
    }
    public static void addCardHoverEffect(Node node) {
        ScaleTransition scaleUp = new ScaleTransition(Duration.millis(140), node);
        scaleUp.setToX(1.025); scaleUp.setToY(1.025);
        scaleUp.setInterpolator(Interpolator.EASE_OUT);

        ScaleTransition scaleDown = new ScaleTransition(Duration.millis(140), node);
        scaleDown.setToX(1.0); scaleDown.setToY(1.0);
        scaleDown.setInterpolator(Interpolator.EASE_IN);

        node.setOnMouseEntered(e -> { scaleDown.stop(); scaleUp.playFromStart(); });
        node.setOnMouseExited(e  -> { scaleUp.stop();   scaleDown.playFromStart(); });
    }
    public static void addClickEffect(Button btn) {
        ScaleTransition press = new ScaleTransition(Duration.millis(80), btn);
        press.setToX(0.95); press.setToY(0.95);
        press.setInterpolator(Interpolator.EASE_IN);

        ScaleTransition release = new ScaleTransition(Duration.millis(120), btn);
        release.setToX(1.0); release.setToY(1.0);
        release.setInterpolator(Interpolator.EASE_OUT);

        btn.setOnMousePressed(e  -> { release.stop(); press.playFromStart(); });
        btn.setOnMouseReleased(e -> { press.stop();   release.playFromStart(); });
    }
    public static void shake(Node node) {
        TranslateTransition shake = new TranslateTransition(Duration.millis(50), node);
        shake.setByX(7);
        shake.setCycleCount(6);
        shake.setAutoReverse(true);
        shake.setOnFinished(e -> node.setTranslateX(0));
        shake.play();
    }
    public static void animateStatCards(Node... cards) {
        for (int i = 0; i < cards.length; i++) {
            playPulseAnimation(cards[i], i * 60);
        }
    }
    public static void addNavHoverEffect(Button btn) {
        TranslateTransition nudgeIn  = new TranslateTransition(Duration.millis(120), btn);
        nudgeIn.setToX(5); nudgeIn.setInterpolator(Interpolator.EASE_OUT);

        TranslateTransition nudgeOut = new TranslateTransition(Duration.millis(120), btn);
        nudgeOut.setToX(0); nudgeOut.setInterpolator(Interpolator.EASE_IN);

        btn.setOnMouseEntered(e -> { nudgeOut.stop(); nudgeIn.playFromStart(); });
        btn.setOnMouseExited(e  -> { nudgeIn.stop();  nudgeOut.playFromStart(); });
    }
}
