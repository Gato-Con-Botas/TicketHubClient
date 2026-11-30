package com.cyberleek.frontend.controller;

import com.cyberleek.frontend.service.ApiException;
import com.cyberleek.frontend.service.AuthService;
import com.cyberleek.frontend.util.AsyncTask;
import com.cyberleek.frontend.util.ViewNavigator;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;

public class ChangePasswordController {
    @FXML private Label subtitleLabel;
    @FXML private PasswordField currentPasswordField;
    @FXML private PasswordField newPasswordField;
    @FXML private PasswordField confirmPasswordField;
    @FXML private Label messageLabel;
    @FXML private Button saveButton;
    @FXML private Button cancelButton;

    private final AuthService authService = new AuthService();
    private boolean mandatory;

    public void setMandatory(boolean mandatory) {
        this.mandatory = mandatory;
        if (mandatory) {
            subtitleLabel.setText("Tu cuenta tiene una contraseña temporal. Cámbiala para continuar.");
            cancelButton.setText("Cerrar Sesión");
        } else {
            subtitleLabel.setText("Actualiza tu contraseña de acceso.");
            cancelButton.setText("Volver");
        }
    }

    @FXML
    public void onSave() {
        String current = currentPasswordField.getText();
        String next = newPasswordField.getText();
        String confirm = confirmPasswordField.getText();

        if (current == null || current.isBlank() || next == null || next.length() < 8 || next.length() > 72) {
            messageLabel.setText("La nueva contraseña debe tener entre 8 y 72 caracteres.");
            return;
        }
        if (!next.equals(confirm)) {
            messageLabel.setText("Las contraseñas nuevas no coinciden.");
            return;
        }

        saveButton.setDisable(true);
        messageLabel.setText("");

        AsyncTask.run(
                () -> {
                    authService.changePassword(current, next);
                    return null;
                },
                v -> {
                    saveButton.setDisable(false);
                    ViewNavigator.showMainLayout();
                },
                err -> {
                    saveButton.setDisable(false);
                    if (err instanceof ApiException apiEx) {
                        messageLabel.setText(apiEx.getMessage());
                    } else {
                        messageLabel.setText("No se pudo actualizar la contraseña.");
                    }
                }
        );
    }

    @FXML
    public void onCancel() {
        if (mandatory) {
            authService.logout();
            ViewNavigator.showLogin(null);
        } else {
            ViewNavigator.showMainLayout();
        }
    }
}
