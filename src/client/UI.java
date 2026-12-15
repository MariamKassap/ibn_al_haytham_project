package client;

import java.util.List;
import java.util.Optional;

import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.GridPane;

/** Small helpers so the screens stay short and readable. */
public final class UI {
    private UI() {}

    /**
     * Builds a TableView whose rows are String[] (the same shape the server sends).
     * Column i shows row[i]. Pass "" as a header to hide that column (e.g. ids we need but don't show).
     */
    public static TableView<String[]> table(String... headers) {
        TableView<String[]> table = new TableView<>();
        for (int i = 0; i < headers.length; i++) {
            final int index = i;
            TableColumn<String[], String> col = new TableColumn<>(headers[i]);
            col.setCellValueFactory(cell -> new SimpleStringProperty(
                    index < cell.getValue().length ? cell.getValue()[index] : ""));
            if (headers[i].isEmpty()) col.setVisible(false);
            table.getColumns().add(col);
        }
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label("No data"));
        return table;
    }

    public static void fill(TableView<String[]> table, List<String[]> rows) {
        table.getItems().setAll(rows);
    }

    /** label / field pairs in a 2-column grid: form("Name:", nameField, "Email:", emailField) */
    public static GridPane form(Object... labelsAndNodes) {
        GridPane g = new GridPane();
        g.setHgap(10);
        g.setVgap(10);
        g.setPadding(new Insets(10));
        for (int i = 0; i < labelsAndNodes.length; i += 2) {
            g.add(new Label((String) labelsAndNodes[i]), 0, i / 2);
            g.add((Node) labelsAndNodes[i + 1], 1, i / 2);
        }
        return g;
    }

    public static void info(String msg) {
        alert(Alert.AlertType.INFORMATION, "Done", msg);
    }

    public static void error(String msg) {
        alert(Alert.AlertType.ERROR, "Error", msg);
    }

    public static boolean confirm(String msg) {
        Alert a = new Alert(Alert.AlertType.CONFIRMATION, msg, ButtonType.YES, ButtonType.NO);
        a.setHeaderText(null);
        a.setTitle("Please confirm");
        Optional<ButtonType> r = a.showAndWait();
        return r.isPresent() && r.get() == ButtonType.YES;
    }

    private static void alert(Alert.AlertType type, String title, String msg) {
        Alert a = new Alert(type, msg);
        a.setHeaderText(null);
        a.setTitle(title);
        a.showAndWait();
    }

    /** The selected row of a table, or null after showing a message. */
    public static String[] selected(TableView<String[]> table, String whatToSelect) {
        String[] row = table.getSelectionModel().getSelectedItem();
        if (row == null) error("Please select " + whatToSelect + " first.");
        return row;
    }

    public static String letter(String grade) {
        if (grade == null || grade.isEmpty()) return "";
        double g = Double.parseDouble(grade);
        return g >= 90 ? "A" : g >= 80 ? "B" : g >= 70 ? "C" : g >= 60 ? "D" : "F";
    }
}
