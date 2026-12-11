package com.cyberleek.frontend.controller;

import com.cyberleek.frontend.model.Event;
import com.cyberleek.frontend.model.Reservation;
import com.cyberleek.frontend.model.SessionManager;
import com.cyberleek.frontend.model.User;
import com.cyberleek.frontend.service.AuthService;
import com.cyberleek.frontend.util.AsyncTask;
import com.cyberleek.frontend.util.Formatters;
import com.cyberleek.frontend.util.ViewNavigator;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class MainLayoutController {
    @FXML private Label roleBadgeLabel;
    @FXML private Label userNameLabel;
    @FXML private Button systemStatusButton;
    @FXML private VBox sidebar;
    @FXML private StackPane contentArea;

    private final AuthService authService = new AuthService();
    private final List<Button> navButtons = new ArrayList<>();
    private Object currentContentController;

    @FXML
    public void initialize() {
        User user = SessionManager.getInstance().getCurrentUser();
        if (user == null) {
            ViewNavigator.showLogin(null);
            return;
        }
        userNameLabel.setText(user.getName() + " (" + user.getEmail() + ")");
        roleBadgeLabel.setText(Formatters.roleLabel(user.getRole()));
        boolean isAdmin = "ADMIN".equals(user.getRole());
        systemStatusButton.setVisible(isAdmin);
        systemStatusButton.setManaged(isAdmin);

        buildSidebar(user.getRole());
    }

    private void buildSidebar(String role) {
        sidebar.getChildren().clear();
        navButtons.clear();

        String safeRole = role != null ? role : "BUYER";
        switch (safeRole) {
            case "ORGANIZER" -> {
                Button btnEvents = addNavButton("Mis Eventos", () -> openView("organizer-events-view.fxml"));
                addNavButton("Tablero de Ventas", () -> openView("organizer-sales-view.fxml"));
                selectNavButton(btnEvents);
                openView("organizer-events-view.fxml");
            }
            case "ADMIN" -> {
                Button btnAdmin = addNavButton("Panel Administrativo", () -> openView("admin-view.fxml"));
                selectNavButton(btnAdmin);
                openView("admin-view.fxml");
            }
            case "STAFF" -> showStaffMobileOnlyNotice();
            default -> { // BUYER
                Button btnCatalog = addNavButton("Cartelera de Eventos", () -> openView("catalog-view.fxml"));
                addNavButton("Mis Boletos y Compras", () -> openView("my-tickets-view.fxml"));
                selectNavButton(btnCatalog);
                openView("catalog-view.fxml");
            }
        }
    }

    private void showStaffMobileOnlyNotice() {
        cleanupCurrentView();
        VBox box = new VBox(12);
        box.setAlignment(Pos.CENTER);
        box.setMaxWidth(520);
        box.getStyleClass().add("dark-panel");

        Label title = new Label("Acceso para Aplicación Móvil");
        title.getStyleClass().add("title-label-light");

        Label detail = new Label("Las funciones del Personal de Evento (validación de boletos con código QR) "
                + "se realizan exclusivamente desde la aplicación móvil de TicketHub.\n\n"
                + "Desde este equipo puedes actualizar tu contraseña o cerrar sesión.");
        detail.setWrapText(true);
        detail.getStyleClass().add("info-text-secondary");

        box.getChildren().addAll(title, detail);
        contentArea.getChildren().setAll(box);
    }

    private Button addNavButton(String title, Runnable action) {
        Button btn = new Button(title);
        btn.setMaxWidth(Double.MAX_VALUE);
        btn.getStyleClass().add("nav-button");
        btn.setOnAction(ev -> {
            selectNavButton(btn);
            action.run();
        });
        navButtons.add(btn);
        sidebar.getChildren().add(btn);
        return btn;
    }

    private void selectNavButton(Button selected) {
        for (Button b : navButtons) {
            b.getStyleClass().remove("nav-button-selected");
        }
        if (selected != null && !selected.getStyleClass().contains("nav-button-selected")) {
            selected.getStyleClass().add("nav-button-selected");
        }
    }

    public void cleanupActiveView() {
        cleanupCurrentView();
    }

    private void cleanupCurrentView() {
        if (currentContentController instanceof CheckoutController cc) {
            cc.stopTimer();
        } else if (currentContentController instanceof CatalogController cat) {
            cat.stopTimer();
        }
    }

    public void openView(String fxmlName) {
        cleanupCurrentView();
        ViewNavigator.LoadedView<Object> loaded = ViewNavigator.loadView(fxmlName);
        currentContentController = loaded.controller;
        contentArea.getChildren().setAll(loaded.root);
    }

    public void openEventDetail(Event event) {
        cleanupCurrentView();
        ViewNavigator.LoadedView<EventDetailController> loaded = ViewNavigator.loadView("event-detail-view.fxml");
        currentContentController = loaded.controller;
        loaded.controller.loadEvent(event.getId());
        contentArea.getChildren().setAll(loaded.root);
    }

    public void openCheckout(Reservation reservation, Event event) {
        cleanupCurrentView();
        SessionManager.getInstance().setActiveReservation(reservation);
        ViewNavigator.LoadedView<CheckoutController> loaded = ViewNavigator.loadView("checkout-view.fxml");
        currentContentController = loaded.controller;
        loaded.controller.setReservation(reservation, event);
        contentArea.getChildren().setAll(loaded.root);
    }

    public void openMyTickets() {
        for (Button b : navButtons) {
            if (b.getText().contains("Boletos")) {
                selectNavButton(b);
                break;
            }
        }
        openView("my-tickets-view.fxml");
    }

    @FXML
    public void onShowHealthDialog() {
        if (!SessionManager.getInstance().hasRole("ADMIN")) return;
        AsyncTask.run(
                authService::getHealth,
                health -> {
                    Dialog<Void> dialog = new Dialog<>();
                    dialog.setTitle("Estado del Sistema");
                    dialog.setHeaderText("Servicios de TicketHub — " + health.overallStatus);
                    dialog.initOwner(ViewNavigator.getPrimaryStage());
                    dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);

                    VBox box = new VBox(10);
                    box.setPadding(new Insets(16));
                    box.setPrefWidth(360);

                    for (Map.Entry<String, String> e : health.services.entrySet()) {
                        boolean isUp = "UP".equalsIgnoreCase(e.getValue());
                        HBox row = new HBox(10);
                        row.setAlignment(Pos.CENTER_LEFT);
                        row.setStyle("-fx-background-color: #131426; -fx-background-radius: 6; -fx-padding: 8 12;");

                        Label svcName = new Label(e.getKey());
                        svcName.setStyle("-fx-text-fill: white; -fx-font-weight: bold;");
                        Region sp = new Region();
                        HBox.setHgrow(sp, Priority.ALWAYS);

                        Label statusBadge = new Label("● " + e.getValue());
                        statusBadge.getStyleClass().add(isUp ? "badge-valid" : "badge-cancelled");

                        row.getChildren().addAll(svcName, sp, statusBadge);
                        box.getChildren().add(row);
                    }

                    dialog.getDialogPane().setContent(box);
                    dialog.showAndWait();
                },
                err -> {
                    Alert alert = new Alert(Alert.AlertType.ERROR, "No se pudo consultar el estado de los servicios.");
                    alert.setTitle("Sin conexión");
                    alert.initOwner(ViewNavigator.getPrimaryStage());
                    alert.showAndWait();
                }
        );
    }

    @FXML
    public void onChangePassword() {
        cleanupCurrentView();
        ViewNavigator.showChangePassword(false);
    }

    @FXML
    public void onLogout() {
        cleanupCurrentView();
        AsyncTask.run(
                () -> {
                    authService.logout();
                    return null;
                },
                v -> ViewNavigator.showLogin(null),
                err -> ViewNavigator.showLogin(null)
        );
    }
}
