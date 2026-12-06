package com.cyberleek.frontend;

import com.cyberleek.frontend.controller.MainLayoutController;
import com.cyberleek.frontend.model.User;
import com.cyberleek.frontend.service.AuthService;
import com.cyberleek.frontend.util.AsyncTask;
import com.cyberleek.frontend.util.ViewNavigator;
import javafx.application.Application;
import javafx.stage.Stage;

public class TicketHubApp extends Application {
    @Override
    public void start(Stage stage) {
        ViewNavigator.init(stage);
        ViewNavigator.showLogin(null);

        AuthService authService = new AuthService();
        AsyncTask.run(
                authService::tryRestoreSession,
                user -> {
                    if (user != null) {
                        routeAuthenticatedUser(user);
                    }
                },
                err -> { /* Sesión previa inválida o servidor apagado; se queda en login */ }
        );
    }

    public static void routeAuthenticatedUser(User user) {
        if (user.isMustChangePassword()) {
            ViewNavigator.showChangePassword(true);
        } else {
            ViewNavigator.showMainLayout();
        }
    }

    @Override
    public void stop() {
        MainLayoutController main = ViewNavigator.getMainLayoutController();
        if (main != null) {
            main.cleanupActiveView();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
