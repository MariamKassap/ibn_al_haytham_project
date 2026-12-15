package client;

import common.Protocol;
import common.Request;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.Separator;
import javafx.scene.control.Tab;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

/** Profile tab shared by all roles. Only e-mail and password are editable ("permitted" fields). */
public class ProfileTab {
    private final Label username = new Label(), fullName = new Label(), role = new Label(),
            department = new Label(), year = new Label();
    private final TextField email = new TextField();
    private final PasswordField oldPass = new PasswordField(), newPass = new PasswordField(),
            confirmPass = new PasswordField();

    public Tab build() {
        Button saveEmail = new Button("Save e-mail");
        saveEmail.setOnAction(e -> Async.call(new Request(Protocol.UPDATE_PROFILE, email.getText().trim()),
                r -> UI.info(r.getMessage())));

        Button changePass = new Button("Change password");
        changePass.setOnAction(e -> changePassword());

        VBox box = new VBox(10,
                title("My Profile"),
                UI.form("Username:", username, "Full name:", fullName, "Role:", role,
                        "Department:", department, "Academic year:", year, "E-mail:", email),
                saveEmail,
                new Separator(),
                title("Change Password"),
                UI.form("Current password:", oldPass, "New password:", newPass, "Confirm new:", confirmPass),
                changePass);
        box.setStyle("-fx-padding: 15;");

        Tab tab = new Tab("Profile", box);
        tab.setOnSelectionChanged(e -> { if (tab.isSelected()) load(); });
        return tab;
    }

    private void load() {
        Async.call(new Request(Protocol.GET_PROFILE), r -> {
            String[] p = r.firstRow();   // [username, full_name, email, role, department, academic_year]
            username.setText(p[0]);
            fullName.setText(p[1]);
            email.setText(p[2]);
            role.setText(p[3]);
            department.setText(p[4]);
            year.setText(p[5]);
        });
    }

    private void changePassword() {
        if (newPass.getText().length() < 4) { UI.error("New password must be at least 4 characters."); return; }
        if (!newPass.getText().equals(confirmPass.getText())) { UI.error("The new passwords don't match."); return; }
        Async.call(new Request(Protocol.CHANGE_PASSWORD, oldPass.getText(), newPass.getText()), r -> {
            oldPass.clear(); newPass.clear(); confirmPass.clear();
            UI.info(r.getMessage());
        });
    }

    static Label title(String text) {
        Label l = new Label(text);
        l.setStyle("-fx-font-size: 16; -fx-font-weight: bold;");
        return l;
    }
}
