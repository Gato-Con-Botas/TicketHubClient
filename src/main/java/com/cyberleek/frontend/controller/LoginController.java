package com.cyberleek.frontend.controller;

import com.cyberleek.frontend.TicketHubApp;
import com.cyberleek.frontend.service.ApiClient;
import com.cyberleek.frontend.service.ApiException;
import com.cyberleek.frontend.service.AuthService;
import com.cyberleek.frontend.util.AsyncTask;
import com.cyberleek.frontend.util.InputValidator;
import com.cyberleek.frontend.util.ViewNavigator;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;

import java.io.IOException;
import java.time.LocalDate;
import java.util.Optional;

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
    @FXML private TextField regPhoneField;
    @FXML private DatePicker regBirthDatePicker;
    @FXML private PasswordField regPasswordField;
    @FXML private TextField regPasswordVisibleField;
    @FXML private CheckBox regShowPasswordCheck;
    @FXML private PasswordField regConfirmPasswordField;
    @FXML private TextField regConfirmPasswordVisibleField;
    @FXML private CheckBox regTermsCheck;
    @FXML private Button registerButton;

    @FXML private Label messageLabel;

    private final AuthService authService = new AuthService();

    @FXML
    public void initialize() {
        loginPasswordVisibleField.textProperty().bindBidirectional(loginPasswordField.textProperty());
        regPasswordVisibleField.textProperty().bindBidirectional(regPasswordField.textProperty());
        regConfirmPasswordVisibleField.textProperty().bindBidirectional(regConfirmPasswordField.textProperty());

        authTabs.getSelectionModel().selectedIndexProperty().addListener((obs, oldIdx, newIdx) -> {
            messageLabel.setText("");
            boolean isLoginTab = newIdx != null && newIdx.intValue() == 0;
            loginButton.setDefaultButton(isLoginTab);
            registerButton.setDefaultButton(!isLoginTab);
        });
        onCheckHealth();
    }

    public void setInitialBanner(String msg) {
        if (msg != null && !msg.isBlank()) {
            showError(msg);
        }
    }

    @FXML
    public void onToggleShowPassword() {
        toggleFieldVisibility(showPasswordCheck.isSelected(), loginPasswordField, loginPasswordVisibleField);
    }

    @FXML
    public void onToggleRegShowPassword() {
        boolean show = regShowPasswordCheck.isSelected();
        toggleFieldVisibility(show, regPasswordField, regPasswordVisibleField);
        toggleFieldVisibility(show, regConfirmPasswordField, regConfirmPasswordVisibleField);
    }

    private void toggleFieldVisibility(boolean show, PasswordField masked, TextField visible) {
        visible.setVisible(show);
        visible.setManaged(show);
        masked.setVisible(!show);
        masked.setManaged(!show);
    }

    @FXML
    public void onConfigureServerUrl() {
        TextInputDialog dialog = new TextInputDialog(ApiClient.getInstance().getBaseUrl());
        dialog.setTitle("Configurar Servidor API");
        dialog.setHeaderText("URL base de TicketHub-API");
        dialog.setContentText("Ingresa la URL del gateway (ej. http://172.178.124.159:8080/api/v1):");
        dialog.initOwner(ViewNavigator.getPrimaryStage());

        Optional<String> entered = dialog.showAndWait();
        if (entered.isEmpty()) return;
        try {
            ApiClient.getInstance().setBaseUrl(entered.get());
            messageLabel.setText("");
            onCheckHealth();
        } catch (IllegalArgumentException ex) {
            showError(ex.getMessage());
        }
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

        boolean remember = rememberMeCheck != null && rememberMeCheck.isSelected();
        AsyncTask.run(
                () -> authService.login(email, password, remember),
                user -> {
                    loginButton.setDisable(false);
                    TicketHubApp.routeAuthenticatedUser(user);
                },
                err -> {
                    loginButton.setDisable(false);
                    showError(describeError(err, "Ocurrió un error inesperado al iniciar sesión."));
                }
        );
    }

    @FXML
    public void onRegister() {
        String name = regNameField.getText() == null ? "" : regNameField.getText().trim();
        String email = regEmailField.getText() == null ? "" : regEmailField.getText().trim();
        String phone = regPhoneField.getText() == null ? "" : regPhoneField.getText().trim();
        LocalDate birthDate = regBirthDatePicker.getValue();
        String password = regPasswordField.getText() == null ? "" : regPasswordField.getText();
        String confirmPassword = regConfirmPasswordField.getText() == null ? "" : regConfirmPasswordField.getText();

        if (!InputValidator.isWithinLength(name, 1, 120)) {
            showError("El nombre debe tener entre 1 y 120 caracteres.");
            return;
        }
        if (!InputValidator.isValidEmail(email)) {
            showError("Ingresa un correo electrónico válido (máximo 255 caracteres).");
            return;
        }
        if (!phone.isBlank() && phone.length() > 20) {
            showError("El teléfono no debe exceder 20 caracteres.");
            return;
        }
        if (birthDate != null && !birthDate.isBefore(LocalDate.now())) {
            showError("La fecha de nacimiento debe ser anterior a hoy.");
            return;
        }
        if (!AuthService.isPasswordWithinByteLimit(password)) {
            showError("La contraseña debe tener mínimo 8 caracteres y máximo 72 bytes UTF-8.");
            return;
        }
        if (!password.equals(confirmPassword)) {
            showError("Las contraseñas no coinciden.");
            return;
        }
        if (!regTermsCheck.isSelected()) {
            showError("Debes aceptar los Términos y el Aviso de Privacidad.");
            return;
        }

        registerButton.setDisable(true);
        messageLabel.setText("");

        boolean remember = rememberMeCheck != null && rememberMeCheck.isSelected();
        AsyncTask.run(
                () -> {
                    authService.registerBuyer(name, email, password, phone, birthDate, true);
                    try {
                        return authService.login(email, password, remember);
                    } catch (Exception loginErr) {
                        throw new AutoLoginException(loginErr);
                    }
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
                    if (err instanceof AutoLoginException) {
                        if (err.getCause() != null) {
                            err.getCause().printStackTrace(System.err);
                        }
                        authTabs.getSelectionModel().select(0);
                        loginEmailField.setText(email);
                        showError("La cuenta se registró correctamente, pero no se pudo iniciar sesión automáticamente. Inicia sesión manualmente.");
                    } else {
                        showError(describeError(err, "No se pudo registrar la cuenta."));
                    }
                }
        );
    }

    private String describeError(Throwable err, String fallbackMessage) {
        if (err instanceof ApiException apiEx) {
            return apiEx.getMessage();
        }
        if (isNetworkError(err)) {
            return "No hay conexión con el servidor.";
        }
        if (err != null) {
            err.printStackTrace(System.err);
        }
        return fallbackMessage;
    }

    private boolean isNetworkError(Throwable err) {
        Throwable current = err;
        while (current != null) {
            if (current instanceof IOException || current instanceof InterruptedException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private static class AutoLoginException extends Exception {
        AutoLoginException(Throwable cause) {
            super(cause);
        }
    }

    private void showError(String text) {
        messageLabel.getStyleClass().removeAll("success-label");
        if (!messageLabel.getStyleClass().contains("error-label")) {
            messageLabel.getStyleClass().add("error-label");
        }
        messageLabel.setText(text);
    }
}
