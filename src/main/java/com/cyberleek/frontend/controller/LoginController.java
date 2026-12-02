package com.cyberleek.frontend.controller;

import com.cyberleek.frontend.TicketHubApp;
import com.cyberleek.frontend.service.ApiException;
import com.cyberleek.frontend.service.AuthService;
import com.cyberleek.frontend.util.AsyncTask;
import com.cyberleek.frontend.util.InputValidator;
import com.cyberleek.frontend.util.ViewNavigator;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;

import java.util.Map;

public class LoginController {
    @FXML private Label healthStatusLabel;
    @FXML private TabPane authTabs;
    @FXML private TextField loginEmailField;
    @FXML private PasswordField loginPasswordField;
    @FXML private TextField loginPasswordVisibleField;
    @FXML private CheckBox showPasswordCheck;
    @FXML private CheckBox rememberMeCheck;
    @FXML private Button loginButton;

    @FXML private TextField regNameField;
    @FXML private TextField regEmailField;
    @FXML private PasswordField regPasswordField;
    @FXML private Button registerButton;

    @FXML private Label messageLabel;

    private final AuthService authService = new AuthService();

    @FXML
    public void initialize() {
        loginPasswordVisibleField.textProperty().bindBidirectional(loginPasswordField.textProperty());
        onCheckHealth();
    }

    public void setInitialBanner(String msg) {
        if (msg != null && !msg.isBlank()) {
            showError(msg);
        }
    }

    @FXML
    public void onToggleShowPassword() {
        boolean show = showPasswordCheck.isSelected();
        loginPasswordVisibleField.setVisible(show);
        loginPasswordVisibleField.setManaged(show);
        loginPasswordField.setVisible(!show);
        loginPasswordField.setManaged(!show);
    }

    @FXML
    public void onCheckHealth() {
        healthStatusLabel.setText("Comprobando conexión...");
        AsyncTask.run(
                authService::getHealth,
                health -> {
                    long downCount = health.services.values().stream()
                            .filter(s -> !"UP".equalsIgnoreCase(s))
                            .count();
                    if (downCount == 0) {
                        healthStatusLabel.setText("Servidor en línea");
                        healthStatusLabel.setStyle("-fx-text-fill: #4caf50;");
                    } else {
                        StringBuilder sb = new StringBuilder("Conexión parcial (");
                        sb.append(downCount).append(" servicio").append(downCount == 1 ? "" : "s").append(" no disponible");
                        if (downCount > 1) sb.append("s");
                        sb.append(")");
                        healthStatusLabel.setText(sb.toString());
                        healthStatusLabel.setStyle("-fx-text-fill: #ffb300;");
                    }
                },
                err -> {
                    healthStatusLabel.setText("Sin conexión con el servidor");
                    healthStatusLabel.setStyle("-fx-text-fill: #ff6b6b;");
                }
        );
    }

    @FXML
    public void onLogin() {
        String email = loginEmailField.getText() == null ? "" : loginEmailField.getText().trim();
        String password = loginPasswordField.getText() == null ? "" : loginPasswordField.getText();
        if (email.isBlank() || password.isBlank()) {
            showError("Ingresa correo electrónico y contraseña.");
            return;
        }

        loginButton.setDisable(true);
        messageLabel.setText("");

        AsyncTask.run(
                () -> authService.login(email, password, rememberMeCheck.isSelected()),
                user -> {
                    loginButton.setDisable(false);
                    TicketHubApp.routeAuthenticatedUser(user);
                },
                err -> {
                    loginButton.setDisable(false);
                    if (err instanceof ApiException apiEx) {
                        showError(apiEx.getMessage());
                    } else {
                        showError("No hay conexión con el servidor.");
                    }
                }
        );
    }

    @FXML
    public void onRegister() {
        String name = regNameField.getText() == null ? "" : regNameField.getText().trim();
        String email = regEmailField.getText() == null ? "" : regEmailField.getText().trim();
        String password = regPasswordField.getText() == null ? "" : regPasswordField.getText();

        if (!InputValidator.isWithinLength(name, 1, 120)) {
            showError("El nombre debe tener entre 1 y 120 caracteres.");
            return;
        }
        if (!InputValidator.isValidEmail(email)) {
            showError("Ingresa un correo electrónico válido (máximo 255 caracteres).");
            return;
        }
        if (!AuthService.isPasswordWithinByteLimit(password)) {
            showError("La contraseña debe tener mínimo 8 caracteres y máximo 72 bytes UTF-8.");
            return;
        }

        registerButton.setDisable(true);
        messageLabel.setText("");

        AsyncTask.run(
                () -> {
                    authService.registerBuyer(name, email, password);
                    return authService.login(email, password, rememberMeCheck.isSelected());
                },
                user -> {
                    registerButton.setDisable(false);
                    Alert ok = new Alert(Alert.AlertType.INFORMATION, "Registro exitoso");
                    ok.setTitle("Registro de Cuenta");
                    ok.setHeaderText(null);
                    ok.initOwner(ViewNavigator.getPrimaryStage());
                    ok.showAndWait();
                    TicketHubApp.routeAuthenticatedUser(user);
                },
                err -> {
                    registerButton.setDisable(false);
                    if (err instanceof ApiException apiEx) {
                        showError(apiEx.getMessage());
                    } else {
                        showError("No se pudo registrar la cuenta.");
                    }
                }
        );
    }

    private void showError(String text) {
        messageLabel.getStyleClass().removeAll("success-label");
        if (!messageLabel.getStyleClass().contains("error-label")) {
            messageLabel.getStyleClass().add("error-label");
        }
        messageLabel.setText(text);
    }
}
