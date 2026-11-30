package com.cyberleek.frontend.controller;

import com.cyberleek.frontend.model.AdminSummary;
import com.cyberleek.frontend.model.SessionManager;
import com.cyberleek.frontend.model.User;
import com.cyberleek.frontend.model.Venue;
import com.cyberleek.frontend.service.ApiException;
import com.cyberleek.frontend.service.AuthService;
import com.cyberleek.frontend.service.CatalogService;
import com.cyberleek.frontend.util.AsyncTask;
import com.cyberleek.frontend.util.Formatters;
import com.cyberleek.frontend.util.ViewNavigator;
import javafx.beans.property.SimpleStringProperty;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;

import java.util.Optional;

public class AdminController {
    @FXML private Label feedbackLabel;

    @FXML private Label sumEventsLabel;
    @FXML private Label sumEventsDetail;
    @FXML private Label sumVenuesLabel;
    @FXML private Label sumUsersLabel;
    @FXML private Label sumUsersDetail;
    @FXML private Label sumSalesLabel;
    @FXML private Label sumSalesDetail;
    @FXML private Label sumWarningLabel;

    @FXML private ComboBox<String> userRoleFilter;
    @FXML private ComboBox<String> userStatusFilter;
    @FXML private TextField userSearchField;
    @FXML private CheckBox includeDeletedCheck;
    @FXML private TableView<User> usersTable;
    @FXML private TableColumn<User, String> colUId;
    @FXML private TableColumn<User, String> colUName;
    @FXML private TableColumn<User, String> colUEmail;
    @FXML private TableColumn<User, String> colURole;
    @FXML private TableColumn<User, String> colUStatus;
    @FXML private TableColumn<User, String> colUOrg;
    @FXML private Button toggleStatusBtn;
    @FXML private Button deleteUserBtn;
    @FXML private Button usersPrevBtn;
    @FXML private Button usersNextBtn;
    @FXML private Label usersPageLabel;

    @FXML private TextField orgNameField;
    @FXML private TextField orgEmailField;
    @FXML private TextField orgCompanyField;
    @FXML private Label orgResultLabel;

    @FXML private TableView<Venue> venuesTable;
    @FXML private TableColumn<Venue, String> colVId;
    @FXML private TableColumn<Venue, String> colVName;
    @FXML private TableColumn<Venue, String> colVAddress;
    @FXML private TableColumn<Venue, String> colVCity;

    private final CatalogService catalogService = new CatalogService();
    private final AuthService authService = new AuthService();

    private int usersPage = 1;
    private int usersTotalPages = 1;

    @FXML
    public void initialize() {
        userRoleFilter.getItems().addAll("Todos", "BUYER", "STAFF", "ORGANIZER", "ADMIN");
        userRoleFilter.getSelectionModel().selectFirst();
        userStatusFilter.getItems().addAll("Todos", "ACTIVE", "SUSPENDED");
        userStatusFilter.getSelectionModel().selectFirst();

        colUId.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getId())));
        colUName.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getName()));
        colUEmail.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getEmail()));
        colURole.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getRole()));
        colUStatus.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getDeletedAt() != null ? "ELIMINADO" : Formatters.statusLabel(c.getValue().getStatus())));
        colUOrg.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getOrganizationName() != null ? c.getValue().getOrganizationName() : ""));

        usersTable.getSelectionModel().selectedItemProperty().addListener((obs, o, sel) -> {
            User me = SessionManager.getInstance().getCurrentUser();
            boolean isSelf = sel != null && me != null && sel.getId() == me.getId();
            boolean isDeleted = sel != null && sel.getDeletedAt() != null;
            toggleStatusBtn.setDisable(sel == null || isSelf || isDeleted);
            deleteUserBtn.setDisable(sel == null || isSelf || isDeleted);
        });

        colVId.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getId())));
        colVName.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getName()));
        colVAddress.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getAddress()));
        colVCity.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCity()));

        onLoadSummary();
        loadUsers();
        onLoadVenues();
    }

    @FXML
    public void onLoadSummary() {
        sumWarningLabel.setText("");
        AsyncTask.run(
                catalogService::getAdminSummary,
                this::renderSummary,
                err -> sumWarningLabel.setText(err instanceof ApiException a ? a.getMessage() : "Error cargando resumen.")
        );
    }

    private void renderSummary(AdminSummary s) {
        sumEventsLabel.setText(String.valueOf(s.getEventsTotal()));
        sumEventsDetail.setText("Publicados: " + s.getEventsByStatus().getOrDefault("PUBLISHED", 0)
                + " · Borrador: " + s.getEventsByStatus().getOrDefault("DRAFT", 0)
                + " · Próximos: " + s.getEventsUpcoming());
        sumVenuesLabel.setText(String.valueOf(s.getVenuesTotal()));

        if (s.getUnavailableSections().contains("users") || s.getUsersTotal() == null) {
            sumUsersLabel.setText("No disponible");
            sumUsersDetail.setText("IdentityService sin respuesta");
        } else {
            sumUsersLabel.setText(String.valueOf(s.getUsersTotal()));
            sumUsersDetail.setText("Suspendidos: " + s.getUsersSuspended());
        }

        if (s.getUnavailableSections().contains("sales") || s.getSalesGrossRevenue() == null) {
            sumSalesLabel.setText("No disponible");
            sumSalesDetail.setText("PurchaseService sin respuesta");
        } else {
            sumSalesLabel.setText(Formatters.formatMoney(s.getSalesGrossRevenue()));
            sumSalesDetail.setText("Compras pagadas: " + s.getSalesPurchases());
        }

        if (!s.getUnavailableSections().isEmpty()) {
            sumWarningLabel.setText("Secciones temporalmente no disponibles: " + String.join(", ", s.getUnavailableSections()));
        }
    }

    @FXML
    public void onFilterUsers() {
        usersPage = 1;
        loadUsers();
    }

    @FXML
    public void onUsersPrev() {
        if (usersPage > 1) {
            usersPage--;
            loadUsers();
        }
    }

    @FXML
    public void onUsersNext() {
        if (usersPage < usersTotalPages) {
            usersPage++;
            loadUsers();
        }
    }

    private void loadUsers() {
        String role = "Todos".equals(userRoleFilter.getValue()) ? null : userRoleFilter.getValue();
        String status = "Todos".equals(userStatusFilter.getValue()) ? null : userStatusFilter.getValue();
        String q = userSearchField.getText();
        boolean includeDel = includeDeletedCheck.isSelected();

        AsyncTask.run(
                () -> authService.adminListUsers(role, status, q, includeDel, usersPage, 20),
                page -> {
                    usersTotalPages = Math.max(1, page.getTotalPages());
                    usersPage = page.getPage();
                    usersPageLabel.setText("Página " + usersPage + " de " + usersTotalPages);
                    usersPrevBtn.setDisable(usersPage <= 1);
                    usersNextBtn.setDisable(usersPage >= usersTotalPages);
                    usersTable.getItems().setAll(page.getItems());
                },
                err -> feedbackLabel.setText(err instanceof ApiException a ? a.getMessage() : "Error cargando usuarios.")
        );
    }

    @FXML
    public void onToggleUserStatus() {
        User sel = usersTable.getSelectionModel().getSelectedItem();
        if (sel == null) return;
        String nextStatus = "ACTIVE".equals(sel.getStatus()) ? "SUSPENDED" : "ACTIVE";
        AsyncTask.run(
                () -> authService.adminChangeUserStatus(sel.getId(), nextStatus),
                updated -> {
                    feedbackLabel.setText("Usuario " + updated.getEmail() + " -> " + updated.getStatus());
                    loadUsers();
                },
                err -> feedbackLabel.setText(err instanceof ApiException a ? a.getMessage() : "Error cambiando estado.")
        );
    }

    @FXML
    public void onDeleteUser() {
        User sel = usersTable.getSelectionModel().getSelectedItem();
        if (sel == null) return;
        AsyncTask.run(
                () -> {
                    authService.adminDeleteUser(sel.getId());
                    return null;
                },
                v -> {
                    feedbackLabel.setText("Cuenta eliminada lógicamente: " + sel.getEmail());
                    loadUsers();
                },
                err -> feedbackLabel.setText(err instanceof ApiException a ? a.getMessage() : "Error eliminando cuenta.")
        );
    }

    @FXML
    public void onCreateOrganizer() {
        String name = orgNameField.getText().trim();
        String email = orgEmailField.getText().trim();
        String org = orgCompanyField.getText().trim();
        if (name.isBlank() || email.isBlank() || org.isBlank()) {
            orgResultLabel.setText("Completa todos los campos del organizador.");
            return;
        }
        AsyncTask.run(
                () -> authService.adminRegisterOrganizer(name, email, org),
                res -> {
                    orgNameField.clear();
                    orgEmailField.clear();
                    orgCompanyField.clear();
                    orgResultLabel.setText(res.credentialsEmailSent
                            ? "Organizador creado (#" + res.user.getId() + "). Credenciales enviadas por correo."
                            : "Organizador creado (#" + res.user.getId() + "), pero el envío de correo falló.");
                    loadUsers();
                },
                err -> orgResultLabel.setText(err instanceof ApiException a ? a.getMessage() : "Error creando organizador.")
        );
    }

    @FXML
    public void onLoadVenues() {
        AsyncTask.run(
                () -> catalogService.listVenues(null, null, 1, 100),
                page -> venuesTable.getItems().setAll(page.getItems()),
                err -> feedbackLabel.setText("Error cargando recintos.")
        );
    }

    @FXML
    public void onCreateVenue() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Nuevo Recinto");
        dialog.initOwner(ViewNavigator.getPrimaryStage());
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));
        TextField nameF = new TextField();
        TextField addrF = new TextField();
        TextField cityF = new TextField();
        grid.addRow(0, new Label("Nombre:"), nameF);
        grid.addRow(1, new Label("Dirección:"), addrF);
        grid.addRow(2, new Label("Ciudad:"), cityF);
        dialog.getDialogPane().setContent(grid);

        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isEmpty() || res.get() != ButtonType.OK) return;

        AsyncTask.run(
                () -> catalogService.createVenue(nameF.getText().trim(), addrF.getText().trim(), cityF.getText().trim()),
                v -> {
                    feedbackLabel.setText("Recinto creado: " + v.getName());
                    onLoadVenues();
                },
                err -> feedbackLabel.setText(err instanceof ApiException a ? a.getMessage() : "Error creando recinto.")
        );
    }

    @FXML
    public void onDeleteVenue() {
        Venue sel = venuesTable.getSelectionModel().getSelectedItem();
        if (sel == null) {
            feedbackLabel.setText("Selecciona un recinto.");
            return;
        }
        AsyncTask.run(
                () -> {
                    catalogService.deleteVenue(sel.getId());
                    return null;
                },
                v -> {
                    feedbackLabel.setText("Recinto eliminado: " + sel.getName());
                    onLoadVenues();
                },
                err -> feedbackLabel.setText(err instanceof ApiException a ? a.getMessage() : "No se pudo eliminar el recinto.")
        );
    }
}
