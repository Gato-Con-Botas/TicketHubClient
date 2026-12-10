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
import com.cyberleek.frontend.util.InputValidator;
import com.cyberleek.frontend.util.VenueMapManager;
import com.cyberleek.frontend.util.ViewNavigator;
import javafx.beans.property.SimpleStringProperty;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.util.StringConverter;

import java.io.File;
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
    @FXML private Label sumGeneratedLabel;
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
    @FXML private TextField orgPhoneField;
    @FXML private TextField orgBusinessNameField;
    @FXML private TextField orgTaxIdField;
    @FXML private TextField orgBusinessAddressField;
    @FXML private TextField orgBusinessCityField;
    @FXML private TextField orgWebsiteField;
    @FXML private TextArea orgDescriptionArea;
    @FXML private Label orgResultLabel;

    @FXML private TextField venueSearchField;
    @FXML private TextField venueCityField;
    @FXML private TableView<Venue> venuesTable;
    @FXML private TableColumn<Venue, String> colVId;
    @FXML private TableColumn<Venue, String> colVName;
    @FXML private TableColumn<Venue, String> colVAddress;
    @FXML private TableColumn<Venue, String> colVCity;
    @FXML private TableColumn<Venue, String> colVState;
    @FXML private TableColumn<Venue, String> colVCapacity;

    private final CatalogService catalogService = new CatalogService();
    private final AuthService authService = new AuthService();

    private int usersPage = 1;
    private int usersTotalPages = 1;

    @FXML
    public void initialize() {
        userRoleFilter.getItems().addAll("Todos", "BUYER", "STAFF", "ORGANIZER", "ADMIN");
        userRoleFilter.setConverter(new StringConverter<>() {
            @Override
            public String toString(String v) {
                return (v == null || "Todos".equals(v)) ? "Todos los roles" : Formatters.roleLabel(v);
            }

            @Override
            public String fromString(String s) { return s; }
        });
        userRoleFilter.getSelectionModel().selectFirst();

        userStatusFilter.getItems().addAll("Todos", "ACTIVE", "SUSPENDED");
        userStatusFilter.setConverter(new StringConverter<>() {
            @Override
            public String toString(String v) {
                return (v == null || "Todos".equals(v)) ? "Todos los estados" : Formatters.statusLabel(v);
            }

            @Override
            public String fromString(String s) { return s; }
        });
        userStatusFilter.getSelectionModel().selectFirst();

        colUId.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getId())));
        colUName.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getName()));
        colUEmail.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getEmail()));
        colURole.setCellValueFactory(c -> new SimpleStringProperty(Formatters.roleLabel(c.getValue().getRole())));
        colUStatus.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getDeletedAt() != null ? "Eliminado" : Formatters.statusLabel(c.getValue().getStatus())));
        colUOrg.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getOrganizationName() != null ? c.getValue().getOrganizationName() : ""));

        toggleStatusBtn.setDisable(true);
        deleteUserBtn.setDisable(true);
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
        colVState.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getState() != null ? c.getValue().getState() : ""));
        colVCapacity.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getMaxCapacity() != null ? String.valueOf(c.getValue().getMaxCapacity()) : "-"));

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
        if (sumGeneratedLabel != null && s.getGeneratedAt() != null) {
            sumGeneratedLabel.setText("Actualizado: " + Formatters.formatInstant(s.getGeneratedAt()));
        }
        sumEventsLabel.setText(String.valueOf(s.getEventsTotal()));
        sumEventsDetail.setText("Pub: " + s.getEventsByStatus().getOrDefault("PUBLISHED", 0)
                + " · Borr: " + s.getEventsByStatus().getOrDefault("DRAFT", 0)
                + " · Canc: " + s.getEventsByStatus().getOrDefault("CANCELLED", 0)
                + " · Próx: " + s.getEventsUpcoming());
        sumVenuesLabel.setText(String.valueOf(s.getVenuesTotal()));

        if (s.getUnavailableSections().contains("users") || s.getUsersTotal() == null) {
            sumUsersLabel.setText("No disponible");
            sumUsersDetail.setText("Servicio de usuarios sin respuesta");
        } else {
            sumUsersLabel.setText(String.valueOf(s.getUsersTotal()));
            sumUsersDetail.setText("Suspendidos: " + s.getUsersSuspended()
                    + " · Compradores: " + s.getUsersByRole().getOrDefault("BUYER", 0)
                    + " · Org: " + s.getUsersByRole().getOrDefault("ORGANIZER", 0)
                    + " · Staff: " + s.getUsersByRole().getOrDefault("STAFF", 0));
        }

        if (s.getUnavailableSections().contains("sales") || s.getSalesGrossRevenue() == null) {
            sumSalesLabel.setText("No disponible");
            sumSalesDetail.setText("Servicio de ventas sin respuesta");
        } else {
            sumSalesLabel.setText(Formatters.formatMoney(s.getSalesGrossRevenue()));
            sumSalesDetail.setText("Compras pagadas: " + s.getSalesPurchases());
        }

        if (!s.getUnavailableSections().isEmpty()) {
            sumWarningLabel.setText("Algunas métricas no están disponibles temporalmente.");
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
                    feedbackLabel.setText("Estado actualizado: " + updated.getEmail() + " (" + Formatters.statusLabel(updated.getStatus()) + ")");
                    loadUsers();
                },
                err -> feedbackLabel.setText(err instanceof ApiException a ? a.getMessage() : "Error cambiando estado.")
        );
    }

    @FXML
    public void onDeleteUser() {
        User sel = usersTable.getSelectionModel().getSelectedItem();
        if (sel == null) return;
        if (!confirmAction("Eliminar Cuenta", "¿Eliminar lógicamente la cuenta '" + sel.getEmail() + "'?")) {
            return;
        }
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
        String phone = orgPhoneField.getText() == null ? "" : orgPhoneField.getText().trim();
        String businessName = orgBusinessNameField.getText() == null ? "" : orgBusinessNameField.getText().trim();
        String taxId = orgTaxIdField.getText() == null ? "" : orgTaxIdField.getText().trim();
        String businessAddr = orgBusinessAddressField.getText() == null ? "" : orgBusinessAddressField.getText().trim();
        String businessCity = orgBusinessCityField.getText() == null ? "" : orgBusinessCityField.getText().trim();
        String website = orgWebsiteField.getText() == null ? "" : orgWebsiteField.getText().trim();
        String desc = orgDescriptionArea.getText() == null ? "" : orgDescriptionArea.getText().trim();

        if (!InputValidator.isWithinLength(name, 1, 120)
                || !InputValidator.isValidEmail(email)
                || !InputValidator.isWithinLength(org, 1, 160)) {
            setOrgResult(true, "Verifica los campos obligatorios: nombre (máx. 120), correo válido (máx. 255) y organización (máx. 160).");
            return;
        }
        if (phone.length() > 20 || taxId.length() > 20 || businessName.length() > 200
                || businessAddr.length() > 255 || businessCity.length() > 120
                || website.length() > 255 || desc.length() > 500) {
            setOrgResult(true, "Uno de los campos opcionales excede su longitud máxima permitida.");
            return;
        }
        AsyncTask.run(
                () -> authService.adminRegisterOrganizer(name, email, org,
                        phone, taxId, businessName, businessAddr, businessCity, website, desc),
                res -> {
                    orgNameField.clear();
                    orgEmailField.clear();
                    orgCompanyField.clear();
                    orgPhoneField.clear();
                    orgBusinessNameField.clear();
                    orgTaxIdField.clear();
                    orgBusinessAddressField.clear();
                    orgBusinessCityField.clear();
                    orgWebsiteField.clear();
                    orgDescriptionArea.clear();
                    setOrgResult(false, res.credentialsEmailSent
                            ? "Organizador creado (#" + res.user.getId() + "). Credenciales enviadas por correo."
                            : "Organizador creado (#" + res.user.getId() + "), pero el envío de correo falló.");
                    loadUsers();
                },
                err -> setOrgResult(true, err instanceof ApiException a ? a.getMessage() : "Error creando organizador.")
        );
    }

    private void setOrgResult(boolean isError, String message) {
        orgResultLabel.getStyleClass().removeAll("error-label", "success-label");
        orgResultLabel.getStyleClass().add(isError ? "error-label" : "success-label");
        orgResultLabel.setText(message);
    }

    @FXML
    public void onLoadVenues() {
        String city = venueCityField != null ? venueCityField.getText() : null;
        String q = venueSearchField != null ? venueSearchField.getText() : null;
        AsyncTask.run(
                () -> catalogService.listVenues(city, q, 1, 100),
                page -> venuesTable.getItems().setAll(page.getItems()),
                err -> feedbackLabel.setText("Error cargando recintos.")
        );
    }

    @FXML
    public void onCreateVenue() {
        openVenueDialog(null);
    }

    @FXML
    public void onEditVenue() {
        Venue sel = venuesTable.getSelectionModel().getSelectedItem();
        if (sel == null) {
            feedbackLabel.setText("Selecciona un recinto para editar.");
            return;
        }
        openVenueDialog(sel);
    }

    private void openVenueDialog(Venue existing) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(existing == null ? "Nuevo Recinto" : "Editar Recinto");
        dialog.initOwner(ViewNavigator.getPrimaryStage());
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));
        TextField nameF = new TextField(existing != null ? existing.getName() : "");
        TextField addrF = new TextField(existing != null ? existing.getAddress() : "");
        TextField cityF = new TextField(existing != null ? existing.getCity() : "");
        TextField stateF = new TextField(existing != null && existing.getState() != null ? existing.getState() : "");
        TextField countryF = new TextField(existing != null && existing.getCountry() != null ? existing.getCountry() : "México");
        TextField postalF = new TextField(existing != null && existing.getPostalCode() != null ? existing.getPostalCode() : "");
        TextField maxCapF = new TextField(existing != null && existing.getMaxCapacity() != null ? String.valueOf(existing.getMaxCapacity()) : "");
        TextField phoneF = new TextField(existing != null && existing.getContactPhone() != null ? existing.getContactPhone() : "");
        TextField accessF = new TextField(existing != null && existing.getAccessNotes() != null ? existing.getAccessNotes() : "");

        grid.addRow(0, new Label("Nombre *:"), nameF);
        grid.addRow(1, new Label("Dirección *:"), addrF);
        grid.addRow(2, new Label("Ciudad *:"), cityF);
        grid.addRow(3, new Label("Estado:"), stateF);
        grid.addRow(4, new Label("País:"), countryF);
        grid.addRow(5, new Label("Código Postal:"), postalF);
        grid.addRow(6, new Label("Aforo máximo:"), maxCapF);
        grid.addRow(7, new Label("Teléfono recinto:"), phoneF);
        grid.addRow(8, new Label("Referencias de acceso:"), accessF);
        dialog.getDialogPane().setContent(grid);

        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isEmpty() || res.get() != ButtonType.OK) return;

        String name = nameF.getText() == null ? "" : nameF.getText().trim();
        String addr = addrF.getText() == null ? "" : addrF.getText().trim();
        String city = cityF.getText() == null ? "" : cityF.getText().trim();
        String state = stateF.getText() == null ? "" : stateF.getText().trim();
        String country = countryF.getText() == null ? "" : countryF.getText().trim();
        String postal = postalF.getText() == null ? "" : postalF.getText().trim();
        String phone = phoneF.getText() == null ? "" : phoneF.getText().trim();
        String access = accessF.getText() == null ? "" : accessF.getText().trim();
        Integer maxCapacity = null;
        if (!maxCapF.getText().isBlank()) {
            try {
                maxCapacity = Integer.parseInt(maxCapF.getText().trim());
                if (maxCapacity < 1 || maxCapacity > 500000) {
                    feedbackLabel.setText("El aforo máximo debe estar entre 1 y 500,000.");
                    return;
                }
            } catch (NumberFormatException ex) {
                feedbackLabel.setText("El aforo máximo debe ser un número entero.");
                return;
            }
        }
        if (!InputValidator.isWithinLength(name, 1, 160)
                || !InputValidator.isWithinLength(addr, 1, 255)
                || !InputValidator.isWithinLength(city, 1, 120)) {
            feedbackLabel.setText("Verifica longitudes de recinto: nombre (máx. 160), dirección (máx. 255), ciudad (máx. 120).");
            return;
        }

        final Integer finalCap = maxCapacity;
        AsyncTask.run(
                () -> existing == null
                        ? catalogService.createVenue(name, addr, city, state, country, postal, finalCap, phone, access)
                        : catalogService.updateVenue(existing.getId(), name, addr, city, state, country, postal, finalCap, phone, access),
                v -> {
                    feedbackLabel.setText("Recinto guardado: " + v.getName());
                    onLoadVenues();
                },
                err -> feedbackLabel.setText(err instanceof ApiException a ? a.getMessage() : "Error guardando recinto.")
        );
    }

    @FXML
    public void onManageVenueMap() {
        Venue sel = venuesTable.getSelectionModel().getSelectedItem();
        if (sel == null) {
            feedbackLabel.setText("Selecciona un recinto para gestionar su mapa de zonas.");
            return;
        }
        Dialog<Void> dlg = new Dialog<>();
        dlg.setTitle("Mapa de Zonas — " + sel.getName());
        dlg.initOwner(ViewNavigator.getPrimaryStage());
        dlg.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);

        VBox content = new VBox(12);
        content.setPadding(new Insets(16));
        content.setPrefWidth(540);

        Label sourceLbl = new Label();
        sourceLbl.getStyleClass().add("info-text-secondary");

        ImageView preview = new ImageView();
        preview.setFitWidth(500);
        preview.setFitHeight(280);
        preview.setPreserveRatio(true);

        Button uploadBtn = new Button("Subir / Cambiar Mapa (JPG o PNG)...");
        uploadBtn.getStyleClass().add("primary-button");

        Button resetBtn = new Button("Restaurar Predeterminado");
        resetBtn.getStyleClass().add("danger-button");

        Runnable refreshPreview = () -> {
            VenueMapManager.ResolvedMap resolved = VenueMapManager.loadVenueMap(sel);
            if (resolved != null && resolved.getImage() != null) {
                preview.setImage(resolved.getImage());
                sourceLbl.setText("Origen actual: " + resolved.getSourceDescription());
                resetBtn.setDisable(!resolved.isCustom());
            } else {
                preview.setImage(null);
                sourceLbl.setText("Sin mapa asignado para este recinto (se mostrará [ ESCENARIO ]).");
                resetBtn.setDisable(true);
            }
        };
        refreshPreview.run();

        uploadBtn.setOnAction(ev -> {
            FileChooser fc = new FileChooser();
            fc.setTitle("Seleccionar Mapa de Zonas (JPG o PNG, máx. 5 MB)");
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Archivos de imagen", "*.jpg", "*.jpeg", "*.png"));
            File file = fc.showOpenDialog(ViewNavigator.getPrimaryStage());
            if (file == null) return;
            try {
                VenueMapManager.saveCustomMap(sel.getId(), file.toPath());
                refreshPreview.run();
                feedbackLabel.setText("Mapa de recinto actualizado para: " + sel.getName());
            } catch (Exception ex) {
                Alert errAlert = new Alert(Alert.AlertType.ERROR, ex.getMessage());
                errAlert.setTitle("Error");
                errAlert.initOwner(ViewNavigator.getPrimaryStage());
                errAlert.showAndWait();
            }
        });

        resetBtn.setOnAction(ev -> {
            try {
                VenueMapManager.clearCustomMap(sel.getId());
                refreshPreview.run();
                feedbackLabel.setText("Mapa personalizado eliminado para: " + sel.getName());
            } catch (Exception ex) {
                feedbackLabel.setText("No se pudo restaurar el mapa.");
            }
        });

        HBox actions = new HBox(10, uploadBtn, resetBtn);
        content.getChildren().addAll(sourceLbl, preview, actions);
        dlg.getDialogPane().setContent(content);
        dlg.showAndWait();
    }

    @FXML
    public void onDeleteVenue() {
        Venue sel = venuesTable.getSelectionModel().getSelectedItem();
        if (sel == null) {
            feedbackLabel.setText("Selecciona un recinto.");
            return;
        }
        if (!confirmAction("Eliminar Recinto", "¿Eliminar el recinto '" + sel.getName() + "'?")) {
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

    private boolean confirmAction(String title, String message) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.OK, ButtonType.CANCEL);
        confirm.setTitle(title);
        confirm.initOwner(ViewNavigator.getPrimaryStage());
        return confirm.showAndWait().filter(b -> b == ButtonType.OK).isPresent();
    }
}
