package ui;

import db.DatabaseConnection;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Stage;
public class App extends Application {

    public static final String APP_TITLE = "HomeHelper — Hostel Management System";
    public static final double MIN_WIDTH  = 1200;
    public static final double MIN_HEIGHT = 750;

    @Override
    public void start(Stage primaryStage) {
        // Warm-up DB connection on start so first DAO call is instant
        try {
            DatabaseConnection.getInstance();
        } catch (Exception e) {
            System.err.println("[App] DB connection failed at startup: " + e.getMessage());
        }

        MainLayout layout = new MainLayout();
        Scene scene = new Scene(layout.getRoot(), MIN_WIDTH, MIN_HEIGHT);

        // Load stylesheet
        String css = getClass().getResource("/ui/styles.css") != null
            ? getClass().getResource("/ui/styles.css").toExternalForm()
            : null;
        if (css != null) {
            scene.getStylesheets().add(css);
        } else {
            // Fallback: inline base style
            scene.getRoot().setStyle("-fx-font-family: 'Segoe UI', Arial, sans-serif;");
        }

        primaryStage.setTitle(APP_TITLE);
        primaryStage.setScene(scene);
        primaryStage.setMinWidth(MIN_WIDTH);
        primaryStage.setMinHeight(MIN_HEIGHT);
        primaryStage.show();

        // Close DB on window close
        primaryStage.setOnCloseRequest(e -> {
            DatabaseConnection.shutdown();
            Platform.exit();
        });
    }

    public static void main(String[] args) {
        launch(args);
    }
}
