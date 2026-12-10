package com.cyberleek.frontend.controller;

import com.cyberleek.frontend.model.Event;
import com.cyberleek.frontend.model.User;
import com.cyberleek.frontend.model.Venue;
import com.cyberleek.frontend.model.ZoneDetail;
import com.cyberleek.frontend.service.ApiException;
import com.cyberleek.frontend.service.AuthService;
import com.cyberleek.frontend.service.CatalogService;
import com.cyberleek.frontend.service.InventoryService;
import com.cyberleek.frontend.util.AsyncTask;
import com.cyberleek.frontend.util.Formatters;
import com.cyberleek.frontend.util.InputValidator;
import com.cyberleek.frontend.util.VenueMapManager;
import com.cyberleek.frontend.util.ViewNavigator;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.util.StringConverter;

import java.io.File;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class OrganizerEventsController {
    @FXML private Label feedbackLabel;
    @FXML private ComboBox<String> statusFilterCombo;
    @FXML private TableView<Event> eventsTable;
    @FXML private TableColumn<Event, String> colEvId;
    @FXML private TableColumn<Event, String> colEvTitle;
    @FXML private TableColumn<Event, String> colEvCategory;
    @FXML private TableColumn<Event, String> colEvVenue;
    @FXML private TableColumn<Event, String> colEvStarts;
    @FXML private TableColumn<Event, String> colEvStatus;
    @FXML private Button evPrevBtn;
    @FXML private Button evNextBtn;
    @FXML private Label evPageLabel;
    @FXML private Button deleteEventButton;

    @FXML private TextField venueSearchField;
    @FXML private TextField venueCityField;
    @FXML private TableView<Venue> venuesTable;
    @FXML private TableColumn<Venue, String> colVenueId;
    @FXML private TableColumn<Venue, String> colVenueName;
    @FXML private TableColumn<Venue, String> colVenueAddress;
    @FXML private TableColumn<Venue, String> colVenueCity;
    @FXML private TableColumn<Venue, String> colVenueState;
    @FXML private TableColumn<Venue, String> colVenueCapacity;

    @FXML private TextField staffNameField;
    @FXML private TextField staffEmailField;
    @FXML private TextField staffPhoneField;
    @FXML private TextField staffJobTitleField;
    @FXML private TableView<User> staffTable;
    @FXML private TableColumn<User, String> colStaffId;
    @FXML private TableColumn<User, String> colStaffName;
    @FXML private TableColumn<User, String> colStaffEmail;
    @FXML private TableColumn<User, String> colStaffPhone;
    @FXML private TableColumn<User, String> colStaffJobTitle;
    @FXML private TableColumn<User, String> colStaffStatus;

    private final CatalogService catalogService = new CatalogService();
    private final InventoryService inventoryService = new InventoryService();
    private final AuthService authService = new AuthService();

    private int eventsPage = 1;
    private int eventsTotalPages = 1;

    @FXML
    public void initialize() {
        statusFilterCombo.getItems().addAll("Todos", "DRAFT", "PUBLISHED", "CANCELLED");
        statusFilterCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(String v) {
                return (v == null || "Todos".equals(v)) ? "Todos los estados" : Formatters.statusLabel(v);
            }

            @Override
            public String fromString(String s) { return s; }
        });
        statusFilterCombo.getSelectionModel().selectFirst();

        colEvId.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getId())));
        colEvTitle.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTitle()));
        colEvCategory.setCellValueFactory(c -> new SimpleStringProperty(Formatters.categoryLabel(c.getValue().getCategory())));
        colEvVenue.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getVenue() != null ? c.getValue().getVenue().getName() + " (" + c.getValue().getVenue().getCity() + ")" : ""));
        colEvStarts.setCellValueFactory(c -> new SimpleStringProperty(Formatters.formatInstant(c.getValue().getStartsAt())));
        colEvStatus.setCellValueFactory(c -> new SimpleStringProperty(Formatters.statusLabel(c.getValue().getStatus())));

        colVenueId.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getId())));
        colVenueName.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getName()));
        colVenueAddress.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getAddress()));
        colVenueCity.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCity()));
        colVenueState.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getState() != null ? c.getValue().getState() : ""));
        colVenueCapacity.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getMaxCapacity() != null ? String.valueOf(c.getValue().getMaxCapacity()) : "-"));

        colStaffId.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getId())));
        colStaffName.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getName()));
        colStaffEmail.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getEmail()));
        colStaffPhone.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPhone() != null ? c.getValue().getPhone() : ""));
        colStaffJobTitle.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getJobTitle() != null ? c.getValue().getJobTitle() : ""));
        colStaffStatus.setCellValueFactory(c -> new SimpleStringProperty(Formatters.statusLabel(c.getValue().getStatus())));

        deleteEventButton.setTooltip(new Tooltip("Solo los eventos en Borrador (DRAFT) pueden eliminarse; los publicados deben cancelarse."));
        eventsTable.getSelectionModel().selectedItemProperty().addListener((obs, o, sel) ->
                deleteEventButton.setDisable(sel == null || !"DRAFT".equals(sel.getStatus())));

        onReloadEvents();
        onLoadVenues();
        onLoadStaff();
    }

    @FXML
    public void onFilterEvents() {
        eventsPage = 1;
        onReloadEvents();
    }

    @FXML
    public void onReloadEvents() {
        String st = statusFilterCombo.getValue();
        String statusParam = (st == null || "Todos".equals(st)) ? null : st;
        AsyncTask.run(
                () -> catalogService.listOrganizerEvents(statusParam, eventsPage, 20),
                page -> {
                    eventsTotalPages = Math.max(1, page.getTotalPages());
                    eventsPage = page.getPage();
                    evPageLabel.setText("Página " + eventsPage + " de " + eventsTotalPages);
                    evPrevBtn.setDisable(eventsPage <= 1);
                    evNextBtn.setDisable(eventsPage >= eventsTotalPages);
                    eventsTable.getItems().setAll(page.getItems());
                },
                err -> setFeedback(err instanceof ApiException a ? a.getMessage() : "Error al cargar eventos.")
        );
    }

    @FXML
    public void onEventsPrev() {
        if (eventsPage > 1) {
            eventsPage--;
            onReloadEvents();
        }
    }

    @FXML
    public void onEventsNext() {
        if (eventsPage < eventsTotalPages) {
            eventsPage++;
            onReloadEvents();
        }
    }

    @FXML
    public void onCreateEvent() {
        openEventFormDialog(null);
    }

    @FXML
    public void onEditEvent() {
        Event selected = eventsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            setFeedback("Selecciona un evento para editar.");
            return;
        }
        if ("CANCELLED".equals(selected.getStatus())) {
            setFeedback("Un evento cancelado no se puede editar.");
            return;
        }
        openEventFormDialog(selected);
    }

    private void openEventFormDialog(Event existing) {
        AsyncTask.run(
                () -> catalogService.listVenues(null, null, 1, 100),
                venuesPage -> showEventDialogWithVenues(existing, venuesPage.getItems()),
                err -> setFeedback("No se pudieron cargar los recintos.")
        );
    }

    private void showEventDialogWithVenues(Event existing, List<Venue> venues) {
        if (venues.isEmpty()) {
            setFeedback("Crea al menos un recinto en la pestaña 'Recintos' primero.");
            return;
        }

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(existing == null ? "Nuevo Evento" : "Editar Evento");
        dialog.initOwner(ViewNavigator.getPrimaryStage());
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));

        TextField titleField = new TextField(existing != null ? existing.getTitle() : "");
        TextArea descArea = new TextArea(existing != null ? existing.getDescription() : "");
        descArea.setPrefRowCount(3);

        ComboBox<String> catCombo = new ComboBox<>(FXCollections.observableArrayList(
                "CONCERT", "RECITAL", "FESTIVAL", "THEATER", "SPORTS", "OTHER"));
        catCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(String object) {
                return Formatters.categoryLabel(object);
            }

            @Override
            public String fromString(String string) {
                return string;
            }
        });
        catCombo.setValue(existing != null ? existing.getCategory() : "CONCERT");

        ComboBox<Venue> venueCombo = new ComboBox<>(FXCollections.observableArrayList(venues));
        if (existing != null && existing.getVenue() != null) {
            venues.stream().filter(v -> v.getId() == existing.getVenue().getId()).findFirst().ifPresent(venueCombo::setValue);
        } else {
            venueCombo.getSelectionModel().selectFirst();
        }

        LocalDate initialDate = existing != null
                ? existing.getStartsAt().atZone(ZoneId.systemDefault()).toLocalDate()
                : LocalDate.now().plusDays(30);
        LocalTime initialTime = existing != null
                ? existing.getStartsAt().atZone(ZoneId.systemDefault()).toLocalTime().withSecond(0).withNano(0)
                : LocalTime.of(20, 0);

        DatePicker datePicker = new DatePicker(initialDate);
        TextField timeField = new TextField(initialTime.toString());
        TextField doorsTimeField = new TextField(existing != null && existing.getDoorsOpenAt() != null
                ? existing.getDoorsOpenAt().atZone(ZoneId.systemDefault()).toLocalTime().withSecond(0).withNano(0).toString()
                : "");
        doorsTimeField.setPromptText("Opcional (ej. 18:30)");

        DatePicker endsDatePicker = new DatePicker(existing != null && existing.getEndsAt() != null
                ? existing.getEndsAt().atZone(ZoneId.systemDefault()).toLocalDate()
                : null);
        TextField endsTimeField = new TextField(existing != null && existing.getEndsAt() != null
                ? existing.getEndsAt().atZone(ZoneId.systemDefault()).toLocalTime().withSecond(0).withNano(0).toString()
                : "");
        endsTimeField.setPromptText("HH:mm (opcional)");

        ComboBox<String> ageCombo = new ComboBox<>(FXCollections.observableArrayList(
                "ALL_AGES", "AGE_13_PLUS", "AGE_16_PLUS", "AGE_18_PLUS"));
        ageCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(String v) { return Formatters.ageRestrictionLabel(v); }
            @Override
            public String fromString(String s) { return s; }
        });
        ageCombo.setValue(existing != null && existing.getAgeRestriction() != null ? existing.getAgeRestriction() : "ALL_AGES");

        TextField lineupField = new TextField(existing != null && existing.getLineup() != null ? existing.getLineup() : "");
        lineupField.setPromptText("Artista principal o lineup (opcional)");
        TextArea policyArea = new TextArea(existing != null && existing.getAccessPolicy() != null ? existing.getAccessPolicy() : "");
        policyArea.setPrefRowCount(2);
        policyArea.setPromptText("Políticas de acceso / reembolso (opcional)");

        grid.addRow(0, new Label("Título *:"), titleField);
        grid.addRow(1, new Label("Categoría *:"), catCombo);
        grid.addRow(2, new Label("Recinto *:"), venueCombo);
        grid.addRow(3, new Label("Fecha inicio *:"), datePicker);
        grid.addRow(4, new Label("Hora inicio (HH:mm) *:"), timeField);
        grid.addRow(5, new Label("Apertura puertas (HH:mm):"), doorsTimeField);
        grid.addRow(6, new Label("Fecha fin (opcional):"), endsDatePicker);
        grid.addRow(7, new Label("Hora fin (HH:mm):"), endsTimeField);
        grid.addRow(8, new Label("Clasificación:"), ageCombo);
        grid.addRow(9, new Label("Lineup / Artista:"), lineupField);
        grid.addRow(10, new Label("Descripción *:"), descArea);
        grid.addRow(11, new Label("Políticas de acceso:"), policyArea);

        dialog.getDialogPane().setContent(grid);

        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isEmpty() || res.get() != ButtonType.OK) return;

        try {
            String title = titleField.getText() == null ? "" : titleField.getText().trim();
            String desc = descArea.getText() == null ? "" : descArea.getText().trim();
            if (title.isBlank() || desc.isBlank() || datePicker.getValue() == null || venueCombo.getValue() == null) {
                showErrorAlert("Por favor llene todos los campos requeridos");
                return;
            }
            if (!InputValidator.isWithinLength(title, 1, 160) || !InputValidator.isWithinLength(desc, 1, 5000)) {
                showErrorAlert("El título debe tener máximo 160 caracteres y la descripción máximo 5000.");
                return;
            }
            LocalTime time = LocalTime.parse(timeField.getText().trim());
            Instant startsAt = LocalDateTime.of(datePicker.getValue(), time)
                    .atZone(ZoneId.systemDefault()).toInstant();
            if (!startsAt.isAfter(Instant.now())) {
                showErrorAlert("La fecha y hora del evento deben ser futuras.");
                return;
            }

            Instant doorsOpenAt = null;
            if (!doorsTimeField.getText().isBlank()) {
                LocalTime dTime = LocalTime.parse(doorsTimeField.getText().trim());
                doorsOpenAt = LocalDateTime.of(datePicker.getValue(), dTime)
                        .atZone(ZoneId.systemDefault()).toInstant();
            }

            Instant endsAt = null;
            if (endsDatePicker.getValue() != null || !endsTimeField.getText().isBlank()) {
                LocalDate eDate = endsDatePicker.getValue() != null ? endsDatePicker.getValue() : datePicker.getValue();
                LocalTime eTime = !endsTimeField.getText().isBlank() ? LocalTime.parse(endsTimeField.getText().trim()) : time.plusHours(3);
                endsAt = LocalDateTime.of(eDate, eTime).atZone(ZoneId.systemDefault()).toInstant();
            }

            long venueId = venueCombo.getValue().getId();
            String cat = catCombo.getValue();
            String age = ageCombo.getValue();
            String lineup = lineupField.getText() == null ? "" : lineupField.getText().trim();
            String policy = policyArea.getText() == null ? "" : policyArea.getText().trim();

            final Instant finalDoors = doorsOpenAt;
            final Instant finalEnds = endsAt;
            AsyncTask.run(
                    () -> existing == null
                            ? catalogService.createEvent(venueId, title, desc, cat, startsAt, finalDoors, finalEnds, age, lineup, policy)
                            : catalogService.updateEvent(existing.getId(), venueId, title, desc, cat, startsAt, finalDoors, finalEnds, age, lineup, policy),
                    ev -> {
                        setFeedback("Evento guardado: " + ev.getTitle());
                        onReloadEvents();
                    },
                    err -> showErrorAlert(err instanceof ApiException a ? a.getMessage() : "Error al guardar evento.")
            );
        } catch (Exception ex) {
            showErrorAlert("Revisa los campos de fecha/hora (formato HH:mm).");
        }
    }

    @FXML
    public void onUploadPoster() {
        Event selected = eventsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            setFeedback("Selecciona un evento para subir su póster.");
            return;
        }
        FileChooser fc = new FileChooser();
        fc.setTitle("Seleccionar Póster (JPG o PNG, máx. 5 MB)");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Archivos de imagen", "*.jpg", "*.jpeg", "*.png"));
        File file = fc.showOpenDialog(ViewNavigator.getPrimaryStage());
        if (file == null) return;

        try {
            long size = Files.size(file.toPath());
            if (size > 5L * 1024 * 1024) {
                showErrorAlert("La imagen supera el límite de 5 MB.");
                return;
            }
            String lower = file.getName().toLowerCase();
            String mime = lower.endsWith(".png") ? "image/png" : "image/jpeg";

            if (!confirmPosterPreview(selected, file, size)) {
                return;
            }

            AsyncTask.run(
                    () -> {
                        catalogService.uploadPoster(selected.getId(), file.toPath(), mime);
                        return null;
                    },
                    v -> {
                        setFeedback("Póster actualizado para: " + selected.getTitle());
                        onReloadEvents();
                    },
                    err -> showErrorAlert(err instanceof ApiException a ? a.getMessage() : "Error subiendo póster.")
            );
        } catch (Exception e) {
            showErrorAlert("No se pudo leer el archivo seleccionado.");
        }
    }

    @FXML
    public void onPublishEvent() {
        Event selected = eventsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            setFeedback("Selecciona un evento.");
            return;
        }
        AsyncTask.run(
                () -> catalogService.changeEventStatus(selected.getId(), "PUBLISHED"),
                ev -> {
                    setFeedback("Evento publicado: " + ev.getTitle());
                    onReloadEvents();
                },
                err -> showErrorAlert(err instanceof ApiException a ? a.getMessage() : "No se pudo publicar el evento.")
        );
    }

    @FXML
    public void onCancelEvent() {
        Event selected = eventsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            setFeedback("Selecciona un evento.");
            return;
        }
        if (!confirmAction("Cancelar Evento",
                "¿Cancelar '" + selected.getTitle() + "'? Esto cancelará sus boletos emitidos y no podrá deshacerse.")) {
            return;
        }
        AsyncTask.run(
                () -> catalogService.changeEventStatus(selected.getId(), "CANCELLED"),
                ev -> {
                    setFeedback("Evento cancelado: " + ev.getTitle());
                    onReloadEvents();
                },
                err -> showErrorAlert(err instanceof ApiException a ? a.getMessage() : "No se pudo cancelar el evento.")
        );
    }

    @FXML
    public void onDeleteEvent() {
        Event selected = eventsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            setFeedback("Selecciona un evento DRAFT.");
            return;
        }
        if (!confirmAction("Eliminar",
                "¿Eliminar el evento '" + selected.getTitle() + "' y sus zonas configuradas?")) {
            return;
        }
        AsyncTask.run(
                () -> {
                    catalogService.deleteEvent(selected.getId());
                    return null;
                },
                v -> {
                    setFeedback("Evento eliminado.");
                    onReloadEvents();
                },
                err -> showErrorAlert(err instanceof ApiException a ? a.getMessage() : "No se pudo eliminar el evento.")
        );
    }

    @FXML
    public void onManageZones() {
        Event selected = eventsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            setFeedback("Selecciona un evento para gestionar sus zonas.");
            return;
        }
        openZonesDialog(selected);
    }

    private void openZonesDialog(Event event) {
        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle("Zonas y Asientos — " + event.getTitle());
        dialog.initOwner(ViewNavigator.getPrimaryStage());
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);

        VBox root = new VBox(12);
        root.setPadding(new Insets(14));
        root.setPrefWidth(700);

        TableView<ZoneDetail> zonesTable = new TableView<>();
        zonesTable.setPrefHeight(220);

        TableColumn<ZoneDetail, String> cName = new TableColumn<>("Zona");
        cName.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getName()));
        cName.setPrefWidth(150);

        TableColumn<ZoneDetail, String> cType = new TableColumn<>("Tipo");
        cType.setCellValueFactory(c -> new SimpleStringProperty(Formatters.zoneTypeLabel(c.getValue().getType())));
        cType.setPrefWidth(100);

        TableColumn<ZoneDetail, String> cPrice = new TableColumn<>("Precio");
        cPrice.setCellValueFactory(c -> new SimpleStringProperty(Formatters.formatMoney(c.getValue().getPrice())));
        cPrice.setPrefWidth(130);

        TableColumn<ZoneDetail, String> cCap = new TableColumn<>("Capacidad");
        cCap.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getCapacity())));
        cCap.setPrefWidth(90);

        TableColumn<ZoneDetail, String> cRes = new TableColumn<>("Reservados");
        cRes.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getReservedCount())));
        cRes.setPrefWidth(90);

        TableColumn<ZoneDetail, String> cSold = new TableColumn<>("Vendidos");
        cSold.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getSoldCount())));
        cSold.setPrefWidth(90);

        zonesTable.getColumns().add(cName);
        zonesTable.getColumns().add(cType);
        zonesTable.getColumns().add(cPrice);
        zonesTable.getColumns().add(cCap);
        zonesTable.getColumns().add(cRes);
        zonesTable.getColumns().add(cSold);

        Label dlgMsg = new Label("");
        dlgMsg.getStyleClass().add("error-label");

        Runnable reloadZones = () -> AsyncTask.run(
                () -> inventoryService.listEventZones(event.getId()),
                list -> zonesTable.getItems().setAll(list),
                err -> dlgMsg.setText(err instanceof ApiException a ? a.getMessage() : "Error cargando zonas.")
        );
        reloadZones.run();

        HBox addBar = new HBox(8);
        TextField zName = new TextField();
        zName.setPromptText("Nombre zona");
        ComboBox<String> zType = new ComboBox<>(FXCollections.observableArrayList("NUMBERED", "GENERAL"));
        zType.setConverter(new StringConverter<>() {
            @Override
            public String toString(String v) { return Formatters.zoneTypeLabel(v); }

            @Override
            public String fromString(String s) { return s; }
        });
        zType.setValue("NUMBERED");
        TextField zPrice = new TextField();
        zPrice.setPromptText("Precio (ej. 1500.00)");
        TextField zCap = new TextField();
        zCap.setPromptText("Capacidad");
        Button addBtn = new Button("Agregar Zona");
        addBtn.getStyleClass().add("primary-button");

        addBtn.setOnAction(ev -> {
            try {
                String name = zName.getText().trim();
                String type = zType.getValue();
                BigDecimal price = new BigDecimal(zPrice.getText().trim());
                int cap = Integer.parseInt(zCap.getText().trim());
                if (!InputValidator.isWithinLength(name, 1, 80)
                        || !InputValidator.isValidZonePrice(price)
                        || !InputValidator.isValidZoneCapacity(cap)) {
                    dlgMsg.setText("Verifica: nombre (1-80), precio (>= 0, máx 99999999.99) y capacidad (1-100000).");
                    return;
                }
                AsyncTask.run(
                        () -> inventoryService.createZone(event.getId(), name, type, price, cap),
                        created -> {
                            zName.clear();
                            zPrice.clear();
                            zCap.clear();
                            dlgMsg.setText("Zona creada: " + created.getName());
                            reloadZones.run();
                        },
                        err -> dlgMsg.setText(err instanceof ApiException a ? a.getMessage() : "Error creando zona.")
                );
            } catch (Exception ex) {
                dlgMsg.setText("Verifica precio decimal y capacidad entera.");
            }
        });
        addBar.getChildren().addAll(zName, zType, zPrice, zCap, addBtn);

        HBox quickRowGenBar = new HBox(8);
        TextField startRowField = new TextField("A");
        startRowField.setPromptText("Fila ini");
        startRowField.setPrefWidth(65);
        TextField endRowField = new TextField("E");
        endRowField.setPromptText("Fila fin");
        endRowField.setPrefWidth(65);
        TextField seatsPerRowField = new TextField("10");
        seatsPerRowField.setPromptText("Asientos/fila");
        seatsPerRowField.setPrefWidth(95);
        Button buildRowsBtn = new Button("Generar filas");
        buildRowsBtn.getStyleClass().add("secondary-button");

        HBox seatBar = new HBox(8);
        TextField rowsInput = new TextField();
        rowsInput.setPromptText("Filas para NUMBERED (ej. A:10, B:10)");
        rowsInput.setPrefWidth(280);

        buildRowsBtn.setOnAction(ev -> {
            String spec = buildRowsSpec(startRowField.getText(), endRowField.getText(), seatsPerRowField.getText());
            if (spec == null) {
                dlgMsg.setText("Indica filas válidas (ej. A a E) y asientos por fila > 0.");
            } else {
                dlgMsg.setText("");
                rowsInput.setText(spec);
            }
        });
        quickRowGenBar.getChildren().addAll(
                new Label("Constructor rápido:"), startRowField, new Label("a"), endRowField,
                new Label("×"), seatsPerRowField, buildRowsBtn);

        Button genSeatsBtn = new Button("Generar Asientos");
        genSeatsBtn.getStyleClass().add("secondary-button");
        Button editZoneBtn = new Button("Editar Zona");
        editZoneBtn.getStyleClass().add("secondary-button");
        Button delZoneBtn = new Button("Borrar Zona");
        delZoneBtn.getStyleClass().add("danger-button");

        genSeatsBtn.setOnAction(ev -> {
            ZoneDetail sel = zonesTable.getSelectionModel().getSelectedItem();
            if (sel == null) {
                dlgMsg.setText("Selecciona una zona NUMBERED de la tabla.");
                return;
            }
            try {
                List<InventoryService.SeatRowInput> rows = parseRowsInput(rowsInput.getText());
                AsyncTask.run(
                        () -> {
                            inventoryService.generateZoneSeats(sel.getId(), rows);
                            return null;
                        },
                        v -> {
                            dlgMsg.setText("Asientos generados correctamente para " + sel.getName());
                            reloadZones.run();
                        },
                        err -> dlgMsg.setText(err instanceof ApiException a ? a.getMessage() : "Error generando asientos.")
                );
            } catch (Exception ex) {
                dlgMsg.setText("Formato inválido. Usa ej: A:10, B:10 (la suma debe igualar capacidad).");
            }
        });

        editZoneBtn.setOnAction(ev -> {
            ZoneDetail sel = zonesTable.getSelectionModel().getSelectedItem();
            if (sel == null) {
                dlgMsg.setText("Selecciona una zona para editar.");
                return;
            }
            openEditZoneDialog(sel, dlgMsg, reloadZones);
        });

        delZoneBtn.setOnAction(ev -> {
            ZoneDetail sel = zonesTable.getSelectionModel().getSelectedItem();
            if (sel == null) {
                dlgMsg.setText("Selecciona una zona para borrar.");
                return;
            }
            if (!confirmAction("Eliminar Zona", "¿Eliminar la zona '" + sel.getName() + "'?")) {
                return;
            }
            AsyncTask.run(
                    () -> {
                        inventoryService.deleteZone(sel.getId());
                        return null;
                    },
                    v -> {
                        dlgMsg.setText("Zona eliminada.");
                        reloadZones.run();
                    },
                    err -> dlgMsg.setText(err instanceof ApiException a ? a.getMessage() : "Error al eliminar zona.")
            );
        });

        seatBar.getChildren().addAll(rowsInput, genSeatsBtn, editZoneBtn, delZoneBtn);
        root.getChildren().addAll(zonesTable, addBar, quickRowGenBar, seatBar, dlgMsg);
        dialog.getDialogPane().setContent(root);
        dialog.showAndWait();
    }

    private boolean confirmPosterPreview(Event event, File file, long sizeBytes) {
        Dialog<ButtonType> dlg = new Dialog<>();
        dlg.setTitle("Vista Previa de Póster — " + event.getTitle());
        dlg.initOwner(ViewNavigator.getPrimaryStage());
        dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        VBox content = new VBox(10);
        content.setPadding(new Insets(14));
        ImageView preview = new ImageView(new Image(file.toURI().toString()));
        preview.setFitWidth(280);
        preview.setFitHeight(180);
        preview.setPreserveRatio(true);

        double kb = sizeBytes / 1024.0;
        Label meta = new Label(String.format("%s (%.1f KB)", file.getName(), kb));
        meta.getStyleClass().add("info-text-secondary");

        content.getChildren().addAll(new Label("¿Subir este póster para '" + event.getTitle() + "'?"), preview, meta);
        dlg.getDialogPane().setContent(content);
        Optional<ButtonType> res = dlg.showAndWait();
        return res.isPresent() && res.get() == ButtonType.OK;
    }

    private static String buildRowsSpec(String startRaw, String endRaw, String countRaw) {
        if (startRaw == null || endRaw == null || countRaw == null) return null;
        String s = startRaw.trim().toUpperCase();
        String e = endRaw.trim().toUpperCase();
        if (s.length() != 1 || e.length() != 1) return null;
        char c1 = s.charAt(0);
        char c2 = e.charAt(0);
        if (c1 < 'A' || c1 > 'Z' || c2 < 'A' || c2 > 'Z' || c2 < c1) return null;
        int qty;
        try {
            qty = Integer.parseInt(countRaw.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
        if (qty <= 0) return null;
        List<String> parts = new ArrayList<>();
        for (char c = c1; c <= c2; c++) {
            parts.add(c + ":" + qty);
        }
        return String.join(", ", parts);
    }

    private void openEditZoneDialog(ZoneDetail sel, Label dlgMsg, Runnable reloadZones) {
        Dialog<ButtonType> editDlg = new Dialog<>();
        editDlg.setTitle("Editar Zona — " + sel.getName());
        editDlg.initOwner(ViewNavigator.getPrimaryStage());
        editDlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        GridPane g = new GridPane();
        g.setHgap(10);
        g.setVgap(10);
        g.setPadding(new Insets(16));

        TextField nameF = new TextField(sel.getName());
        Label typeLbl = new Label(sel.getType() + " (no editable)");
        TextField priceF = new TextField(sel.getPrice() != null ? sel.getPrice().toPlainString() : "0.00");
        TextField capF = new TextField(String.valueOf(sel.getCapacity()));

        g.addRow(0, new Label("Nombre:"), nameF);
        g.addRow(1, new Label("Tipo:"), typeLbl);
        g.addRow(2, new Label("Precio (MXN):"), priceF);
        g.addRow(3, new Label("Capacidad:"), capF);
        editDlg.getDialogPane().setContent(g);

        Optional<ButtonType> res = editDlg.showAndWait();
        if (res.isEmpty() || res.get() != ButtonType.OK) return;

        try {
            String name = nameF.getText() == null ? "" : nameF.getText().trim();
            BigDecimal price = new BigDecimal(priceF.getText().trim());
            int cap = Integer.parseInt(capF.getText().trim());
            if (!InputValidator.isWithinLength(name, 1, 80)
                    || !InputValidator.isValidZonePrice(price)
                    || !InputValidator.isValidZoneCapacity(cap)) {
                dlgMsg.setText("Verifica: nombre (1-80), precio (>= 0, máx 99999999.99) y capacidad (1-100000).");
                return;
            }
            AsyncTask.run(
                    () -> inventoryService.updateZone(sel.getId(), name, sel.getType(), price, cap),
                    updated -> {
                        dlgMsg.setText("Zona actualizada: " + updated.getName());
                        reloadZones.run();
                    },
                    err -> dlgMsg.setText(err instanceof ApiException a ? a.getMessage() : "Error actualizando zona.")
            );
        } catch (Exception ex) {
            dlgMsg.setText("Verifica precio decimal y capacidad entera.");
        }
    }

    private List<InventoryService.SeatRowInput> parseRowsInput(String raw) {
        List<InventoryService.SeatRowInput> rows = new ArrayList<>();
        java.util.Set<String> seenLabels = new java.util.HashSet<>();
        String[] parts = raw.split(",");
        for (String p : parts) {
            String[] kv = p.trim().split(":");
            if (kv.length != 2) throw new IllegalArgumentException();
            String label = kv[0].trim();
            int count = Integer.parseInt(kv[1].trim());
            if (!InputValidator.isWithinLength(label, 1, 10)
                    || !seenLabels.add(label)
                    || count < 1 || count > 500) {
                throw new IllegalArgumentException();
            }
            rows.add(new InventoryService.SeatRowInput(label, count));
        }
        if (rows.isEmpty()) throw new IllegalArgumentException();
        return rows;
    }

    private static class AssignedStaffRow {
        final long userId;
        final String label;

        AssignedStaffRow(long userId, String label) {
            this.userId = userId;
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    @FXML
    public void onManageEventStaff() {
        Event selected = eventsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            setFeedback("Selecciona un evento.");
            return;
        }
        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle("Staff Asignado — " + selected.getTitle());
        dialog.initOwner(ViewNavigator.getPrimaryStage());
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);

        VBox box = new VBox(10);
        box.setPadding(new Insets(14));
        box.setPrefWidth(480);

        ListView<AssignedStaffRow> assignedList = new ListView<>();
        assignedList.setPrefHeight(160);
        ComboBox<User> staffCombo = new ComboBox<>();
        staffCombo.setMaxWidth(Double.MAX_VALUE);
        Label msg = new Label("");

        Runnable refresh = () -> AsyncTask.run(
                () -> {
                    List<CatalogService.EventStaffAssignment> assigned = catalogService.listEventStaff(selected.getId());
                    List<User> allStaff = authService.listMyStaff("ACTIVE", 1, 100).getItems();
                    return new Object[]{assigned, allStaff};
                },
                res -> {
                    @SuppressWarnings("unchecked")
                    List<CatalogService.EventStaffAssignment> assigned = (List<CatalogService.EventStaffAssignment>) res[0];
                    @SuppressWarnings("unchecked")
                    List<User> allStaff = (List<User>) res[1];
                    staffCombo.getItems().setAll(allStaff);
                    if (!allStaff.isEmpty()) staffCombo.getSelectionModel().selectFirst();

                    assignedList.getItems().clear();
                    for (CatalogService.EventStaffAssignment a : assigned) {
                        String base = allStaff.stream().filter(u -> u.getId() == a.userId)
                                .map(u -> u.getId() + " — " + u.getName() + " (" + u.getEmail() + ")")
                                .findFirst().orElse("Usuario #" + a.userId);
                        String extra = "";
                        if (a.assignedGate != null && !a.assignedGate.isBlank()) {
                            extra += " · Puerta: " + a.assignedGate;
                        }
                        if (a.shiftNotes != null && !a.shiftNotes.isBlank()) {
                            extra += " · " + a.shiftNotes;
                        }
                        assignedList.getItems().add(new AssignedStaffRow(a.userId, base + extra));
                    }
                },
                err -> msg.setText(err instanceof ApiException a ? a.getMessage() : "Error cargando staff.")
        );
        refresh.run();

        TextField gateField = new TextField();
        gateField.setPromptText("Puerta asignada (opcional, ej. Puerta A)");
        TextField shiftNotesField = new TextField();
        shiftNotesField.setPromptText("Notas de turno (opcional)");

        Button assignBtn = new Button("Asignar al Evento");
        assignBtn.getStyleClass().add("primary-button");
        assignBtn.setOnAction(ev -> {
            User u = staffCombo.getValue();
            if (u == null) return;
            String gate = gateField.getText() == null ? "" : gateField.getText().trim();
            String notes = shiftNotesField.getText() == null ? "" : shiftNotesField.getText().trim();
            AsyncTask.run(
                    () -> {
                        catalogService.assignEventStaff(selected.getId(), u.getId(), gate, notes);
                        return null;
                    },
                    v -> {
                        gateField.clear();
                        shiftNotesField.clear();
                        msg.setText("Asignado: " + u.getName());
                        refresh.run();
                    },
                    err -> msg.setText(err instanceof ApiException a ? a.getMessage() : "Error asignando.")
            );
        });

        Button removeBtn = new Button("Quitar Seleccionado");
        removeBtn.getStyleClass().add("danger-button");
        removeBtn.setOnAction(ev -> {
            AssignedStaffRow sel = assignedList.getSelectionModel().getSelectedItem();
            if (sel == null) return;
            AsyncTask.run(
                    () -> {
                        catalogService.unassignEventStaff(selected.getId(), sel.userId);
                        return null;
                    },
                    v -> {
                        msg.setText("Asignación removida.");
                        refresh.run();
                    },
                    err -> msg.setText(err instanceof ApiException a ? a.getMessage() : "Error removiendo.")
            );
        });

        HBox btns = new HBox(10, assignBtn, removeBtn);
        box.getChildren().addAll(new Label("Personal asignado:"), assignedList,
                new Label("Seleccionar personal activo:"), staffCombo, gateField, shiftNotesField, btns, msg);
        dialog.getDialogPane().setContent(box);
        dialog.showAndWait();
    }

    @FXML
    public void onLoadVenues() {
        AsyncTask.run(
                () -> catalogService.listVenues(venueCityField.getText(), venueSearchField.getText(), 1, 100),
                page -> venuesTable.getItems().setAll(page.getItems()),
                err -> setFeedback("Error cargando recintos.")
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
            setFeedback("Selecciona un recinto.");
            return;
        }
        openVenueDialog(sel);
    }

    @FXML
    public void onManageVenueMap() {
        Venue sel = venuesTable.getSelectionModel().getSelectedItem();
        if (sel == null) {
            setFeedback("Selecciona un recinto para gestionar su mapa de zonas.");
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
                setFeedback("Mapa de recinto actualizado para: " + sel.getName());
            } catch (Exception ex) {
                showErrorAlert(ex.getMessage());
            }
        });

        resetBtn.setOnAction(ev -> {
            try {
                VenueMapManager.clearCustomMap(sel.getId());
                refreshPreview.run();
                setFeedback("Mapa personalizado eliminado para: " + sel.getName());
            } catch (Exception ex) {
                showErrorAlert("No se pudo restaurar el mapa.");
            }
        });

        HBox actions = new HBox(10, uploadBtn, resetBtn);
        content.getChildren().addAll(sourceLbl, preview, actions);
        dlg.getDialogPane().setContent(content);
        dlg.showAndWait();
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
                    showErrorAlert("El aforo máximo debe estar entre 1 y 500,000.");
                    return;
                }
            } catch (NumberFormatException ex) {
                showErrorAlert("El aforo máximo debe ser un número entero.");
                return;
            }
        }
        if (!InputValidator.isWithinLength(name, 1, 160)
                || !InputValidator.isWithinLength(addr, 1, 255)
                || !InputValidator.isWithinLength(city, 1, 120)) {
            showErrorAlert("Verifica longitudes: nombre (máx. 160), dirección (máx. 255) y ciudad (máx. 120).");
            return;
        }

        final Integer finalCap = maxCapacity;
        AsyncTask.run(
                () -> existing == null
                        ? catalogService.createVenue(name, addr, city, state, country, postal, finalCap, phone, access)
                        : catalogService.updateVenue(existing.getId(), name, addr, city, state, country, postal, finalCap, phone, access),
                v -> {
                    setFeedback("Recinto guardado: " + v.getName());
                    onLoadVenues();
                },
                err -> showErrorAlert(err instanceof ApiException a ? a.getMessage() : "Error guardando recinto.")
        );
    }

    @FXML
    public void onLoadStaff() {
        AsyncTask.run(
                () -> authService.listMyStaff(null, 1, 100),
                page -> staffTable.getItems().setAll(page.getItems()),
                err -> setFeedback("Error cargando staff.")
        );
    }

    @FXML
    public void onRegisterStaff() {
        String name = staffNameField.getText().trim();
        String email = staffEmailField.getText().trim();
        String phone = staffPhoneField.getText() == null ? "" : staffPhoneField.getText().trim();
        String jobTitle = staffJobTitleField.getText() == null ? "" : staffJobTitleField.getText().trim();
        if (!InputValidator.isWithinLength(name, 1, 120) || !InputValidator.isValidEmail(email)) {
            setFeedback("Ingresa nombre (1-120 caracteres) y correo válido (máx. 255).");
            return;
        }
        if (phone.length() > 20 || jobTitle.length() > 80) {
            setFeedback("Teléfono (máx. 20) o puesto (máx. 80) excede el límite.");
            return;
        }
        AsyncTask.run(
                () -> authService.registerMyStaff(name, email, phone, jobTitle),
                res -> {
                    staffNameField.clear();
                    staffEmailField.clear();
                    staffPhoneField.clear();
                    staffJobTitleField.clear();
                    setFeedback(res.credentialsEmailSent
                            ? "Staff registrado; credenciales enviadas por correo."
                            : "Staff registrado, pero falló el envío de correo.");
                    onLoadStaff();
                },
                err -> showErrorAlert(err instanceof ApiException a ? a.getMessage() : "No se pudo registrar staff.")
        );
    }

    private void setFeedback(String text) {
        feedbackLabel.setText(text);
    }

    private boolean confirmAction(String title, String message) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.OK, ButtonType.CANCEL);
        confirm.setTitle(title);
        confirm.initOwner(ViewNavigator.getPrimaryStage());
        return confirm.showAndWait().filter(b -> b == ButtonType.OK).isPresent();
    }

    private void showErrorAlert(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message);
        alert.setTitle("Error");
        alert.initOwner(ViewNavigator.getPrimaryStage());
        alert.showAndWait();
    }
}
