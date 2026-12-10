package com.cyberleek.frontend.util;

import com.cyberleek.frontend.TicketHubApp;
import com.cyberleek.frontend.controller.MainLayoutController;
import com.cyberleek.frontend.model.SessionManager;
import com.cyberleek.frontend.service.ApiClient;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Stage;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;

public final class ViewNavigator {
    private static Stage primaryStage;
    private static MainLayoutController mainLayoutController;

    private ViewNavigator() {}

    public static void init(Stage stage) {
        primaryStage = stage;
        try (InputStream iconStream = ViewNavigator.class.getResourceAsStream("/com/cyberleek/frontend/images/tickethub-logo.png")) {
            if (iconStream != null) {
                stage.getIcons().add(new Image(iconStream));
            }
        } catch (IOException ignored) {
        }
        ApiClient.getInstance().setOnSessionExpired(() -> Platform.runLater(() -> {
            SessionManager.getInstance().clear();
            showLogin("Tu sesión expiró. Inicia sesión de nuevo.");
        }));
    }

    public static Stage getPrimaryStage() {
        return primaryStage;
    }

    public static void showLogin(String bannerMessage) {
        mainLayoutController = null;
        try {
            FXMLLoader loader = createLoader("login-view.fxml");
            Parent root = loader.load();
            Object ctrl = loader.getController();
            if (bannerMessage != null && ctrl instanceof com.cyberleek.frontend.controller.LoginController lc) {
                lc.setInitialBanner(bannerMessage);
            }
            setRootScene(root, "TicketHub - Iniciar Sesión");
        } catch (IOException e) {
            throw new RuntimeException("No se pudo cargar login-view.fxml", e);
        }
    }

    public static void showChangePassword(boolean mandatory) {
        mainLayoutController = null;
        try {
            FXMLLoader loader = createLoader("change-password-view.fxml");
            Parent root = loader.load();
            if (loader.getController() instanceof com.cyberleek.frontend.controller.ChangePasswordController ctrl) {
                ctrl.setMandatory(mandatory);
            }
            setRootScene(root, "TicketHub - Cambiar Contraseña");
        } catch (IOException e) {
            throw new RuntimeException("No se pudo cargar change-password-view.fxml", e);
        }
    }

    public static void showMainLayout() {
        try {
            FXMLLoader loader = createLoader("main-layout.fxml");
            Parent root = loader.load();
            mainLayoutController = loader.getController();
            setRootScene(root, "TicketHub - Sistema de Boletos");
        } catch (IOException e) {
            throw new RuntimeException("No se pudo cargar main-layout.fxml", e);
        }
    }

    public static MainLayoutController getMainLayoutController() {
        return mainLayoutController;
    }

    public static <T> LoadedView<T> loadView(String fxmlName) {
        try {
            FXMLLoader loader = createLoader(fxmlName);
            Parent root = loader.load();
            return new LoadedView<>(root, loader.getController());
        } catch (IOException e) {
            throw new RuntimeException("No se pudo cargar la vista: " + fxmlName, e);
        }
    }

    private static FXMLLoader createLoader(String fxmlName) {
        URL resource = TicketHubApp.class.getResource("views/" + fxmlName);
        if (resource == null) {
            throw new IllegalStateException("Recurso FXML no encontrado: views/" + fxmlName);
        }
        return new FXMLLoader(resource);
    }

    private static void setRootScene(Parent root, String title) {
        Scene scene = primaryStage.getScene();
        if (scene == null) {
            scene = new Scene(root, 1200, 800);
            URL css = TicketHubApp.class.getResource("styles.css");
            if (css != null) {
                scene.getStylesheets().add(css.toExternalForm());
            }
            primaryStage.setScene(scene);
        } else {
            scene.setRoot(root);
        }
        primaryStage.setTitle(title);
        primaryStage.setMinWidth(1000);
        primaryStage.setMinHeight(700);
        if (!primaryStage.isShowing()) {
            primaryStage.show();
        }
    }

    public static class LoadedView<T> {
        public final Parent root;
        public final T controller;

        public LoadedView(Parent root, T controller) {
            this.root = root;
            this.controller = controller;
        }
    }
}
