package client;

import common.Protocol;
import common.Request;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TabPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.stage.Stage;

/**
 * JavaFX entry point. One Stage (window), and we swap its Scene root:
 * login screen -> role dashboard -> (logout) -> login screen.
 */
public class ClientMain extends Application {
    private static Stage stage;
    private static Scene scene;

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage primaryStage) {
        stage = primaryStage;
        scene = new Scene(new Region(), 1000, 650);
        stage.setScene(scene);
        stage.setTitle("Smart University");
        stage.setOnCloseRequest(e -> ServerConnection.get().close());
        showLogin();
        stage.show();
    }

    static Scene scene() { return scene; }

    static void showLogin() {
        Session.clear();
        stage.setTitle("Smart University - Login");
        scene.setRoot(new LoginView().getRoot());
    }

    /** Role-based access: every role gets a different dashboard. */
    static void showDashboard() {
        TabPane tabs = switch (Session.role) {
            case "STUDENT"    -> new StudentView().getTabs();
            case "INSTRUCTOR" -> new InstructorView().getTabs();
            case "ADMIN"      -> new AdminView().getTabs();
            default -> throw new IllegalStateException("Unknown role " + Session.role);
        };
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        stage.setTitle("Smart University - " + Session.role);
        scene.setRoot(withTopBar(tabs));
    }

    /** Top bar: "Welcome, name (ROLE)" ........ [Logout] */
    private static Parent withTopBar(TabPane tabs) {
        Label welcome = new Label("Welcome, " + Session.fullName + "  (" + Session.role + ")");
        welcome.setStyle("-fx-font-size: 15; -fx-font-weight: bold; -fx-text-fill: white;");

        Button logout = new Button("Logout");
        logout.setOnAction(e -> {
            if (UI.confirm("Log out?")) {
                Async.call(new Request(Protocol.LOGOUT), r -> showLogin(), err -> showLogin());
            }
        });

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox bar = new HBox(10, welcome, spacer, logout);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(10));
        bar.setStyle("-fx-background-color: #1f4e79;");

        BorderPane root = new BorderPane(tabs);
        root.setTop(bar);
        return root;
    }
}
