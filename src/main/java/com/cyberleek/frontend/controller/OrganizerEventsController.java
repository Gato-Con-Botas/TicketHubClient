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

    @FXML private TextField venueSearchField;
    @FXML private TextField venueCityField;
    @FXML private TableView<Venue> venuesTable;
    @FXML private TableColumn<Venue, String> colVenueId;
    @FXML private TableColumn<Venue, String> colVenueName;
    @FXML private TableColumn<Venue, String> colVenueAddress;
    @FXML private TableColumn<Venue, String> colVenueCity;

    @FXML private TextField staffNameField;
    @FXML private TextField staffEmailField;
    @FXML private TableView<User> staffTable;
    @FXML private TableColumn<User, String> colStaffId;
    @FXML private TableColumn<User, String> colStaffName;
    @FXML private TableColumn<User, String> colStaffEmail;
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

        colStaffId.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getId())));
        colStaffName.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getName()));
        colStaffEmail.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getEmail()));
        colStaffStatus.setCellValueFactory(c -> new SimpleStringProperty(Formatters.statusLabel(c.getValue().getStatus())));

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

        grid.addRow(0, new Label("Título:"), titleField);
        grid.addRow(1, new Label("Categoría:"), catCombo);
        grid.addRow(2, new Label("Recinto:"), venueCombo);
        grid.addRow(3, new Label("Fecha:"), datePicker);
        grid.addRow(4, new Label("Hora (HH:mm):"), timeField);
        grid.addRow(5, new Label("Descripción:"), descArea);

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
            long venueId = venueCombo.getValue().getId();
            String cat = catCombo.getValue();

            AsyncTask.run(
                    () -> existing == null
                            ? catalogService.createEvent(venueId, title, desc, cat, startsAt)
                            : catalogService.updateEvent(existing.getId(), venueId, title, desc, cat, startsAt),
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
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Imágenes JPG/PNG", "*.jpg", "*.jpeg", "*.png"));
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
        if (!confirmAction("Eliminar Borrador",
                "¿Eliminar el borrador '" + selected.getTitle() + "' y sus zonas configuradas?")) {
            return;
        }
        AsyncTask.run(
                () -> {
                    catalogService.deleteEvent(selected.getId());
                    return null;
                },
                v -> {
                    setFeedback("Borrador eliminado.");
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

        HBox seatBar = new HBox(8);
        TextField rowsInput = new TextField();
        rowsInput.setPromptText("Filas para NUMBERED (ej. A:10, B:10)");
        rowsInput.setPrefWidth(280);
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
        root.getChildren().addAll(zonesTable, addBar, seatBar, dlgMsg);
        dialog.getDialogPane().setContent(root);
        dialog.showAndWait();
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
                        String label = allStaff.stream().filter(u -> u.getId() == a.userId)
                                .map(u -> u.getId() + " — " + u.getName() + " (" + u.getEmail() + ")")
                                .findFirst().orElse("Usuario #" + a.userId);
                        assignedList.getItems().add(new AssignedStaffRow(a.userId, label));
                    }
                },
                err -> msg.setText(err instanceof ApiException a ? a.getMessage() : "Error cargando staff.")
        );
        refresh.run();

        Button assignBtn = new Button("Asignar al Evento");
        assignBtn.getStyleClass().add("primary-button");
        assignBtn.setOnAction(ev -> {
            User u = staffCombo.getValue();
            if (u == null) return;
            AsyncTask.run(
                    () -> {
                        catalogService.assignEventStaff(selected.getId(), u.getId());
                        return null;
                    },
                    v -> {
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
        box.getChildren().addAll(new Label("Personal asignado:"), assignedList, new Label("Seleccionar personal activo:"), staffCombo, btns, msg);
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
        grid.addRow(0, new Label("Nombre:"), nameF);
        grid.addRow(1, new Label("Dirección:"), addrF);
        grid.addRow(2, new Label("Ciudad:"), cityF);
        dialog.getDialogPane().setContent(grid);

        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isEmpty() || res.get() != ButtonType.OK) return;

        String name = nameF.getText() == null ? "" : nameF.getText().trim();
        String addr = addrF.getText() == null ? "" : addrF.getText().trim();
        String city = cityF.getText() == null ? "" : cityF.getText().trim();
        if (!InputValidator.isWithinLength(name, 1, 160)
                || !InputValidator.isWithinLength(addr, 1, 255)
                || !InputValidator.isWithinLength(city, 1, 120)) {
            showErrorAlert("Verifica longitudes: nombre (máx. 160), dirección (máx. 255) y ciudad (máx. 120).");
            return;
        }

        AsyncTask.run(
                () -> existing == null
                        ? catalogService.createVenue(name, addr, city)
                        : catalogService.updateVenue(existing.getId(), name, addr, city),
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
        if (!InputValidator.isWithinLength(name, 1, 120) || !InputValidator.isValidEmail(email)) {
            setFeedback("Ingresa nombre (1-120 caracteres) y correo válido (máx. 255).");
            return;
        }
        AsyncTask.run(
                () -> authService.registerMyStaff(name, email),
                res -> {
                    staffNameField.clear();
                    staffEmailField.clear();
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
