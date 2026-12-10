package com.cyberleek.frontend.controller;

import com.cyberleek.frontend.model.Event;
import com.cyberleek.frontend.model.Reservation;
import com.cyberleek.frontend.model.Seat;
import com.cyberleek.frontend.model.SeatMap;
import com.cyberleek.frontend.model.SeatRow;
import com.cyberleek.frontend.model.SessionManager;
import com.cyberleek.frontend.model.Venue;
import com.cyberleek.frontend.model.ZoneAvailability;
import com.cyberleek.frontend.service.ApiException;
import com.cyberleek.frontend.service.CatalogService;
import com.cyberleek.frontend.service.InventoryService;
import com.cyberleek.frontend.util.AsyncTask;
import com.cyberleek.frontend.util.Formatters;
import com.cyberleek.frontend.util.VenueMapManager;
import com.cyberleek.frontend.util.ViewNavigator;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public class EventDetailController {
    @FXML private Label eventTitleLabel;
    @FXML private Label eventMetaLabel;
    @FXML private ProgressIndicator loadingIndicator;
    @FXML private Label soldOutBanner;
    @FXML private StackPane posterContainer;
    @FXML private ImageView posterImageView;
    @FXML private Label venueLabel;
    @FXML private Label descriptionLabel;
    @FXML private Label stageFallbackBanner;
    @FXML private VBox venueMapBox;
    @FXML private Label venueMapTitleLabel;
    @FXML private Label mapZoomLabel;
    @FXML private ScrollPane venueMapScroll;
    @FXML private StackPane venueMapCanvas;
    @FXML private ImageView venueMapImageView;
    @FXML private VBox zonesContainer;
    @FXML private VBox selectionSummaryBox;
    @FXML private Label ticketCountLabel;
    @FXML private Label estimatedTotalLabel;
    @FXML private Label errorLabel;
    @FXML private Button reserveButton;

    private final CatalogService catalogService = new CatalogService();
    private final InventoryService inventoryService = new InventoryService();

    private long eventId;
    private Event currentEvent;
    private double mapZoom = 1.0;
    private double mapBaseWidth = 620.0;
    private double mapBaseHeight = 290.0;
    private static final double MIN_MAP_ZOOM = 0.5;
    private static final double MAX_MAP_ZOOM = 3.0;
    private static final double ZOOM_STEP = 0.25;
    private final Map<Long, SelectedSeatInfo> selectedSeats = new LinkedHashMap<>();
    private final Map<Long, ToggleButton> seatButtons = new HashMap<>();
    private final Map<Long, Integer> generalQuantities = new LinkedHashMap<>();
    private final Map<Long, ZoneAvailability> zoneById = new HashMap<>();
    private final Set<Long> highlightedUnavailableSeats = new HashSet<>();

    private static class SelectedSeatInfo {
        final long seatId;
        final String zoneName;
        final String label;
        final BigDecimal price;

        SelectedSeatInfo(long seatId, String zoneName, String label, BigDecimal price) {
            this.seatId = seatId;
            this.zoneName = zoneName;
            this.label = label;
            this.price = price;
        }
    }

    private static class LoadedEventData {
        final Event event;
        final InventoryService.EventAvailability availability;
        final Map<Long, SeatMap> seatMaps;

        LoadedEventData(Event event, InventoryService.EventAvailability availability, Map<Long, SeatMap> seatMaps) {
            this.event = event;
            this.availability = availability;
            this.seatMaps = seatMaps;
        }
    }

    public void loadEvent(long eventId) {
        this.eventId = eventId;
        this.highlightedUnavailableSeats.clear();
        reloadData();
    }

    private void reloadData() {
        errorLabel.setText("");
        posterImageView.setImage(null);
        zonesContainer.getChildren().clear();
        selectedSeats.clear();
        seatButtons.clear();
        generalQuantities.clear();
        zoneById.clear();
        updateSummary();
        setLoading(true);

        boolean isBuyer = SessionManager.getInstance().hasRole("BUYER");
        reserveButton.setDisable(!isBuyer);
        if (!isBuyer) {
            errorLabel.setText("Inicia sesión como Comprador para reservar boletos.");
        }

        AsyncTask.run(
                () -> {
                    Event ev = catalogService.getEvent(eventId);
                    InventoryService.EventAvailability avail = inventoryService.getEventAvailability(eventId);
                    Map<Long, SeatMap> maps = new LinkedHashMap<>();
                    for (ZoneAvailability z : avail.zones) {
                        if (z.isNumbered()) {
                            maps.put(z.getId(), inventoryService.getZoneSeatMap(z.getId()));
                        }
                    }
                    return new LoadedEventData(ev, avail, maps);
                },
                this::renderEventData,
                err -> {
                    setLoading(false);
                    if (err instanceof ApiException apiEx &&
                            ("EVENT_NOT_FOUND".equals(apiEx.getCode())
                                    || "EVENT_CANCELLED".equals(apiEx.getCode())
                                    || "EVENT_NOT_AVAILABLE".equals(apiEx.getCode()))) {
                        showAlertAndReturn(apiEx.getMessage());
                    } else {
                        errorLabel.setText(err instanceof ApiException a ? a.getMessage() : "Error cargando disponibilidad.");
                    }
                }
        );
    }

    private void setLoading(boolean loading) {
        if (loadingIndicator != null) {
            loadingIndicator.setVisible(loading);
            loadingIndicator.setManaged(loading);
        }
    }

    private void renderEventData(LoadedEventData data) {
        setLoading(false);
        this.currentEvent = data.event;
        Event ev = data.event;
        eventTitleLabel.setText(ev.getTitle());
        StringBuilder meta = new StringBuilder();
        meta.append(Formatters.categoryLabel(ev.getCategory()))
                .append(" · ").append(Formatters.formatInstant(ev.getStartsAt()));
        if (ev.getAgeRestriction() != null) {
            meta.append(" · ").append(Formatters.ageRestrictionLabel(ev.getAgeRestriction()));
        }
        if (ev.getDoorsOpenAt() != null) {
            meta.append(" · Puertas: ").append(Formatters.formatInstant(ev.getDoorsOpenAt()));
        }
        eventMetaLabel.setText(meta.toString());

        StringBuilder descBuilder = new StringBuilder(ev.getDescription() != null ? ev.getDescription() : "");
        if (ev.getLineup() != null && !ev.getLineup().isBlank()) {
            descBuilder.append("\n\nLineup: ").append(ev.getLineup());
        }
        if (ev.getAccessPolicy() != null && !ev.getAccessPolicy().isBlank()) {
            descBuilder.append("\nPolíticas de acceso: ").append(ev.getAccessPolicy());
        }
        descriptionLabel.setText(descBuilder.toString());

        if (ev.getVenue() != null) {
            StringBuilder v = new StringBuilder(ev.getVenue().getName())
                    .append(" — ").append(ev.getVenue().getAddress())
                    .append(", ").append(ev.getVenue().getCity());
            if (ev.getVenue().getState() != null && !ev.getVenue().getState().isBlank()) {
                v.append(", ").append(ev.getVenue().getState());
            }
            if (ev.getVenue().getMaxCapacity() != null) {
                v.append(" · Aforo máx.: ").append(ev.getVenue().getMaxCapacity());
            }
            venueLabel.setText(v.toString());
        }
        if (ev.getPosterUrl() != null && !ev.getPosterUrl().isBlank()) {
            AsyncTask.run(
                    () -> catalogService.downloadPoster(ev.getPosterUrl()),
                    img -> {
                        if (img != null && !img.isError()) {
                            posterImageView.setImage(img);
                        }
                    },
                    err -> {}
            );
        }

        renderVenueMap(ev.getVenue());

        soldOutBanner.setVisible(data.availability.soldOut);
        soldOutBanner.setManaged(data.availability.soldOut);
        if (data.availability.soldOut) {
            reserveButton.setDisable(true);
        }

        for (ZoneAvailability z : data.availability.zones) {
            zoneById.put(z.getId(), z);
            VBox zoneBox = new VBox(10);
            zoneBox.getStyleClass().add("map-container");

            HBox header = new HBox(12);
            header.setAlignment(Pos.CENTER_LEFT);
            Label zName = new Label(z.getName() + " (" + Formatters.zoneTypeLabel(z.getType()) + ")");
            zName.getStyleClass().add("subtitle-label");
            Label zPrice = new Label(Formatters.formatMoney(z.getPrice()));
            zPrice.setStyle("-fx-text-fill: #4dd0e1; -fx-font-weight: bold;");
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            Label zAvail = new Label(z.isSoldOut() ? "Agotada" : "Disponibles: " + z.getAvailable() + " / " + z.getCapacity());
            zAvail.getStyleClass().add(z.isSoldOut() ? "badge-cancelled" : "badge-valid");
            header.getChildren().addAll(zName, zPrice, spacer, zAvail);
            zoneBox.getChildren().add(header);

            if (z.isNumbered()) {
                SeatMap map = data.seatMaps.get(z.getId());
                if (map != null) {
                    ScrollPane mapScroll = new ScrollPane(buildSeatGrid(z, map));
                    mapScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
                    mapScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
                    mapScroll.setFitToHeight(true);
                    mapScroll.setStyle("-fx-background-color: transparent;");
                    zoneBox.getChildren().add(mapScroll);
                }
            } else {
                int maxQty = Math.min(10, Math.max(0, z.getAvailable()));
                HBox genBox = new HBox(12);
                genBox.setAlignment(Pos.CENTER_LEFT);
                Label lbl = new Label("Cantidad de boletos generales:");
                lbl.getStyleClass().add("field-label");
                Spinner<Integer> spinner = new Spinner<>();
                SpinnerValueFactory.IntegerSpinnerValueFactory factory =
                        new SpinnerValueFactory.IntegerSpinnerValueFactory(0, maxQty, 0);
                spinner.setValueFactory(factory);
                spinner.setDisable(maxQty == 0);
                final boolean[] adjusting = {false};
                spinner.valueProperty().addListener((obs, oldV, newV) -> {
                    if (adjusting[0]) return;
                    int qty = newV == null ? 0 : newV;
                    int otherCount = totalSelectedCountExcludingZone(z.getId());
                    int maxAllowedForZone = Math.max(0, 10 - otherCount);
                    if (qty > maxAllowedForZone) {
                        adjusting[0] = true;
                        factory.setValue(maxAllowedForZone);
                        adjusting[0] = false;
                        qty = maxAllowedForZone;
                        errorLabel.setText("Máximo 10 boletos por reserva.");
                    } else {
                        errorLabel.setText("");
                    }
                    if (qty == 0) {
                        generalQuantities.remove(z.getId());
                    } else {
                        generalQuantities.put(z.getId(), qty);
                    }
                    updateSummary();
                });
                genBox.getChildren().addAll(lbl, spinner);
                zoneBox.getChildren().add(genBox);
            }
            zonesContainer.getChildren().add(zoneBox);
        }
    }

    private GridPane buildSeatGrid(ZoneAvailability zone, SeatMap map) {
        GridPane grid = new GridPane();
        grid.setHgap(6);
        grid.setVgap(6);

        int rowIdx = 0;
        for (SeatRow row : map.getRows()) {
            Label rowLbl = new Label("Fila " + row.getRowLabel());
            rowLbl.setMinWidth(55);
            rowLbl.getStyleClass().add("field-label");
            grid.add(rowLbl, 0, rowIdx);

            int colIdx = 1;
            for (Seat seat : row.getSeats()) {
                String label = row.getRowLabel() + seat.getSeatNumber();
                ToggleButton btn = new ToggleButton(label);
                btn.setUserData(seat.getId());
                seatButtons.put(seat.getId(), btn);

                if (!seat.isAvailable()) {
                    btn.setDisable(true);
                    if ("RESERVED".equals(seat.getStatus())) {
                        btn.getStyleClass().add("seat-reserved");
                        btn.setTooltip(new Tooltip("Apartado temporalmente"));
                    } else {
                        btn.getStyleClass().add("seat-taken");
                        btn.setTooltip(new Tooltip("Vendido"));
                    }
                    if (highlightedUnavailableSeats.contains(seat.getId())) {
                        btn.setStyle("-fx-border-color: #ff6b6b; -fx-border-width: 2;");
                    }
                } else {
                    btn.getStyleClass().add("seat-available");
                    btn.selectedProperty().addListener((obs, wasSelected, isSelected) -> {
                        if (isSelected) {
                            if (totalSelectedCount() >= 10) {
                                btn.setSelected(false);
                                errorLabel.setText("Máximo 10 boletos por reserva.");
                                return;
                            }
                            errorLabel.setText("");
                            btn.getStyleClass().remove("seat-available");
                            btn.getStyleClass().add("seat-selected");
                            selectedSeats.put(seat.getId(), new SelectedSeatInfo(seat.getId(), zone.getName(), label, zone.getPrice()));
                        } else {
                            btn.getStyleClass().remove("seat-selected");
                            btn.getStyleClass().add("seat-available");
                            selectedSeats.remove(seat.getId());
                        }
                        updateSummary();
                    });
                }
                grid.add(btn, colIdx++, rowIdx);
            }
            rowIdx++;
        }
        return grid;
    }

    private int totalSelectedCount() {
        int gen = generalQuantities.values().stream().mapToInt(Integer::intValue).sum();
        return selectedSeats.size() + gen;
    }

    private int totalSelectedCountExcludingZone(long excludedZoneId) {
        int gen = generalQuantities.entrySet().stream()
                .filter(e -> e.getKey() != excludedZoneId)
                .mapToInt(Map.Entry::getValue)
                .sum();
        return selectedSeats.size() + gen;
    }

    private void updateSummary() {
        selectionSummaryBox.getChildren().clear();
        BigDecimal total = BigDecimal.ZERO;

        for (SelectedSeatInfo s : selectedSeats.values()) {
            HBox row = new HBox(6);
            row.setAlignment(Pos.CENTER_LEFT);
            Label itemLbl = new Label("• " + s.zoneName + " · " + s.label + " — " + Formatters.formatMoney(s.price));
            itemLbl.getStyleClass().add("field-label");
            itemLbl.setWrapText(true);
            HBox.setHgrow(itemLbl, Priority.ALWAYS);
            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);

            Button removeBtn = new Button("✕");
            removeBtn.getStyleClass().add("chip-remove-btn");
            removeBtn.setTooltip(new Tooltip("Quitar asiento " + s.label));
            removeBtn.setOnAction(ev -> {
                ToggleButton seatBtn = seatButtons.get(s.seatId);
                if (seatBtn != null && seatBtn.isSelected()) {
                    seatBtn.setSelected(false);
                } else {
                    selectedSeats.remove(s.seatId);
                    updateSummary();
                }
            });

            row.getChildren().addAll(itemLbl, sp, removeBtn);
            selectionSummaryBox.getChildren().add(row);
            total = total.add(s.price);
        }

        for (Map.Entry<Long, Integer> e : generalQuantities.entrySet()) {
            ZoneAvailability z = zoneById.get(e.getKey());
            if (z != null && e.getValue() > 0) {
                BigDecimal sub = z.getPrice().multiply(BigDecimal.valueOf(e.getValue()));
                Label itemLbl = new Label("• " + z.getName() + " x" + e.getValue() + " — " + Formatters.formatMoney(sub));
                itemLbl.getStyleClass().add("field-label");
                selectionSummaryBox.getChildren().add(itemLbl);
                total = total.add(sub);
            }
        }

        int count = totalSelectedCount();
        ticketCountLabel.setText(count + " / 10");
        estimatedTotalLabel.setText(Formatters.formatMoney(total));
    }

    private void renderVenueMap(Venue venue) {
        VenueMapManager.ResolvedMap resolved = VenueMapManager.loadVenueMap(venue);
        if (resolved == null || resolved.getImage() == null) {
            venueMapBox.setVisible(false);
            venueMapBox.setManaged(false);
            stageFallbackBanner.setVisible(true);
            stageFallbackBanner.setManaged(true);
            return;
        }

        stageFallbackBanner.setVisible(false);
        stageFallbackBanner.setManaged(false);
        venueMapBox.setVisible(true);
        venueMapBox.setManaged(true);

        Image img = resolved.getImage();
        venueMapTitleLabel.setText("Mapa de Zonas del Recinto"
                + (venue != null && venue.getName() != null ? " — " + venue.getName() : ""));
        venueMapImageView.setImage(img);

        double imgW = img.getWidth() > 0 ? img.getWidth() : 620.0;
        double imgH = img.getHeight() > 0 ? img.getHeight() : 290.0;
        double scale = Math.min(640.0 / imgW, 290.0 / imgH);
        mapBaseWidth = imgW * scale;
        mapBaseHeight = imgH * scale;
        mapZoom = 1.0;
        applyMapZoom();

        venueMapCanvas.setOnScroll(ev -> {
            if (ev.getDeltaY() == 0) return;
            adjustMapZoom(ev.getDeltaY() > 0 ? ZOOM_STEP : -ZOOM_STEP);
            ev.consume();
        });
    }

    @FXML
    public void onZoomInMap() {
        adjustMapZoom(ZOOM_STEP);
    }

    @FXML
    public void onZoomOutMap() {
        adjustMapZoom(-ZOOM_STEP);
    }

    @FXML
    public void onResetZoomMap() {
        mapZoom = 1.0;
        applyMapZoom();
        venueMapScroll.setHvalue(0.5);
        venueMapScroll.setVvalue(0.5);
    }

    private void adjustMapZoom(double delta) {
        double next = Math.max(MIN_MAP_ZOOM, Math.min(MAX_MAP_ZOOM, mapZoom + delta));
        if (Math.abs(next - mapZoom) < 0.001) return;
        mapZoom = next;
        applyMapZoom();
    }

    private void applyMapZoom() {
        double w = mapBaseWidth * mapZoom;
        double h = mapBaseHeight * mapZoom;
        venueMapImageView.setFitWidth(w);
        venueMapImageView.setFitHeight(h);
        venueMapCanvas.setMinSize(w + 20, h + 20);
        venueMapCanvas.setPrefSize(w + 20, h + 20);
        mapZoomLabel.setText(Math.round(mapZoom * 100) + "%");
    }

    @FXML
    public void onReserve() {
        int count = totalSelectedCount();
        if (count == 0) {
            errorLabel.setText("Selecciona al menos un asiento o boleto general.");
            return;
        }
        if (count > 10) {
            errorLabel.setText("El máximo permitido por reserva es de 10 boletos.");
            return;
        }

        reserveButton.setDisable(true);
        errorLabel.setText("");

        List<Long> seatIds = new ArrayList<>(selectedSeats.keySet());
        Map<Long, Integer> genMap = new LinkedHashMap<>(generalQuantities);

        AsyncTask.run(
                () -> inventoryService.createReservation(eventId, seatIds, genMap),
                reservation -> {
                    reserveButton.setDisable(false);
                    MainLayoutController main = ViewNavigator.getMainLayoutController();
                    if (main != null) {
                        main.openCheckout(reservation, currentEvent);
                    }
                },
                err -> {
                    reserveButton.setDisable(false);
                    if (err instanceof ApiException apiEx) {
                        handleReservationError(apiEx);
                    } else {
                        errorLabel.setText("Error de red al intentar reservar.");
                    }
                }
        );
    }

    private void handleReservationError(ApiException apiEx) {
        switch (apiEx.getCode()) {
            case "SEAT_UNAVAILABLE" -> {
                highlightedUnavailableSeats.clear();
                if (apiEx.getDetails() != null && apiEx.getDetails().has("unavailableSeatIds")) {
                    apiEx.getDetails().get("unavailableSeatIds").forEach(n -> highlightedUnavailableSeats.add(n.asLong()));
                }
                errorLabel.setText(apiEx.getMessage() + ". Mapa actualizado; elige otros asientos.");
                reloadData();
            }
            case "ZONE_CAPACITY_EXCEEDED" -> {
                int avail = apiEx.getDetails() != null ? apiEx.getDetails().path("available").asInt(0) : 0;
                errorLabel.setText(apiEx.getMessage() + " (Disponibles: " + avail + ").");
            }
            case "ACTIVE_RESERVATION_EXISTS" -> {
                long existingId = apiEx.getDetails() != null ? apiEx.getDetails().path("reservationId").asLong(0) : 0;
                offerResumeOrCancel(existingId);
            }
            case "EVENT_NOT_AVAILABLE" -> showAlertAndReturn(apiEx.getMessage());
            default -> errorLabel.setText(apiEx.getMessage());
        }
    }

    private void offerResumeOrCancel(long existingReservationId) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Reserva Activa Existente");
        alert.setHeaderText("Ya tienes una reserva activa (#" + existingReservationId + ")");
        alert.setContentText("Solo puedes tener una reserva activa a la vez. ¿Deseas retomarla en Checkout o cancelarla para hacer una nueva?");
        alert.initOwner(ViewNavigator.getPrimaryStage());

        ButtonType resumeBtn = new ButtonType("Retomar Checkout");
        ButtonType cancelResBtn = new ButtonType("Cancelar Reserva Anterior");
        ButtonType closeBtn = ButtonType.CANCEL;
        alert.getButtonTypes().setAll(resumeBtn, cancelResBtn, closeBtn);

        Optional<ButtonType> choice = alert.showAndWait();
        if (choice.isPresent() && choice.get() == resumeBtn) {
            AsyncTask.run(
                    inventoryService::getActiveReservation,
                    res -> {
                        MainLayoutController main = ViewNavigator.getMainLayoutController();
                        if (main != null) {
                            AsyncTask.run(
                                    () -> catalogService.getEvent(res.getEventId()),
                                    ev -> main.openCheckout(res, ev),
                                    e -> main.openCheckout(res, null)
                            );
                        }
                    },
                    err -> errorLabel.setText("La reserva anterior ya expiró; intenta reservar de nuevo.")
            );
        } else if (choice.isPresent() && choice.get() == cancelResBtn && existingReservationId > 0) {
            AsyncTask.run(
                    () -> inventoryService.cancelReservation(existingReservationId),
                    res -> {
                        errorLabel.setText("Reserva anterior cancelada. Ya puedes pulsar Reservar de nuevo.");
                        reloadData();
                    },
                    err -> {
                        errorLabel.setText(err instanceof ApiException a ? a.getMessage() : "No se pudo cancelar.");
                        reloadData();
                    }
            );
        }
    }

    private void showAlertAndReturn(String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING, message);
        alert.setTitle("Evento no disponible");
        alert.initOwner(ViewNavigator.getPrimaryStage());
        alert.showAndWait();
        onBackToCatalog();
    }

    @FXML
    public void onBackToCatalog() {
        MainLayoutController main = ViewNavigator.getMainLayoutController();
        if (main != null) {
            main.openView("catalog-view.fxml");
        }
    }
}
