package com.cyberleek.frontend.controller;

import com.cyberleek.frontend.model.Event;
import com.cyberleek.frontend.model.PageResult;
import com.cyberleek.frontend.model.Reservation;
import com.cyberleek.frontend.model.SessionManager;
import com.cyberleek.frontend.service.ApiException;
import com.cyberleek.frontend.service.CatalogService;
import com.cyberleek.frontend.service.InventoryService;
import com.cyberleek.frontend.util.AsyncTask;
import com.cyberleek.frontend.util.Formatters;
import com.cyberleek.frontend.util.ViewNavigator;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import javafx.util.Duration;
import javafx.scene.image.ImageView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

public class CatalogController {
    @FXML private HBox activeReservationBanner;
    @FXML private Label activeReservationLabel;
    @FXML private ProgressIndicator loadingIndicator;
    @FXML private Label statusLabel;
    @FXML private TextField searchField;
    @FXML private ComboBox<CategoryOption> categoryCombo;
    @FXML private TextField cityField;
    @FXML private DatePicker fromDatePicker;
    @FXML private DatePicker toDatePicker;
    @FXML private Label emptyLabel;
    @FXML private FlowPane eventsFlow;
    @FXML private Button prevButton;
    @FXML private Button nextButton;
    @FXML private Label pageLabel;

    private final CatalogService catalogService = new CatalogService();
    private final InventoryService inventoryService = new InventoryService();
    private int currentPage = 1;
    private int totalPages = 1;
    private Reservation activeReservation;
    private Timeline reservationTimer;
    private int reservationSecondsLeft;

    private static class CategoryOption {
        final String value;
        final String label;

        CategoryOption(String value, String label) {
            this.value = value;
            this.label = label;
        }

        @Override
        public String toString() { return label; }
    }

    @FXML
    public void initialize() {
        categoryCombo.getItems().addAll(
                new CategoryOption(null, "Todas las categorías"),
                new CategoryOption("CONCERT", "Concierto"),
                new CategoryOption("RECITAL", "Recital"),
                new CategoryOption("FESTIVAL", "Festival"),
                new CategoryOption("THEATER", "Teatro"),
                new CategoryOption("SPORTS", "Deportes"),
                new CategoryOption("OTHER", "Otro")
        );
        categoryCombo.getSelectionModel().selectFirst();

        loadEvents();
        checkActiveReservation();
    }

    private void checkActiveReservation() {
        stopTimer();
        if (!SessionManager.getInstance().hasRole("BUYER")) return;
        AsyncTask.run(
                inventoryService::getActiveReservation,
                res -> {
                    this.activeReservation = res;
                    this.reservationSecondsLeft = Math.max(0, res.getSecondsRemaining());
                    if (reservationSecondsLeft <= 0) {
                        hideActiveReservationBanner();
                        return;
                    }
                    activeReservationLabel.setText("Tienes una reserva activa (expira en "
                            + Formatters.formatCountdown(reservationSecondsLeft) + ")");
                    activeReservationBanner.setVisible(true);
                    activeReservationBanner.setManaged(true);
                    startReservationCountdown();
                },
                err -> hideActiveReservationBanner()
        );
    }

    private void startReservationCountdown() {
        stopTimer();
        reservationTimer = new Timeline(new KeyFrame(Duration.seconds(1), ev -> {
            reservationSecondsLeft--;
            if (reservationSecondsLeft <= 0) {
                stopTimer();
                hideActiveReservationBanner();
                activeReservation = null;
            } else {
                activeReservationLabel.setText("Tienes una reserva activa (expira en "
                        + Formatters.formatCountdown(reservationSecondsLeft) + ")");
            }
        }));
        reservationTimer.setCycleCount(Animation.INDEFINITE);
        reservationTimer.play();
    }

    private void hideActiveReservationBanner() {
        activeReservationBanner.setVisible(false);
        activeReservationBanner.setManaged(false);
    }

    public void stopTimer() {
        if (reservationTimer != null) {
            reservationTimer.stop();
            reservationTimer = null;
        }
    }

    @FXML
    public void onResumeActiveReservation() {
        if (activeReservation == null) return;
        MainLayoutController main = ViewNavigator.getMainLayoutController();
        if (main == null) return;

        AsyncTask.run(
                () -> catalogService.getEvent(activeReservation.getEventId()),
                event -> main.openCheckout(activeReservation, event),
                err -> main.openCheckout(activeReservation, null)
        );
    }

    @FXML
    public void onSearch() {
        currentPage = 1;
        loadEvents();
    }

    @FXML
    public void onClearFilters() {
        searchField.clear();
        cityField.clear();
        categoryCombo.getSelectionModel().selectFirst();
        if (fromDatePicker != null) fromDatePicker.setValue(null);
        if (toDatePicker != null) toDatePicker.setValue(null);
        currentPage = 1;
        loadEvents();
    }

    @FXML
    public void onPrevPage() {
        if (currentPage > 1) {
            currentPage--;
            loadEvents();
        }
    }

    @FXML
    public void onNextPage() {
        if (currentPage < totalPages) {
            currentPage++;
            loadEvents();
        }
    }

    private void loadEvents() {
        String q = searchField.getText();
        CategoryOption catOpt = categoryCombo.getValue();
        String category = catOpt != null ? catOpt.value : null;
        String city = cityField.getText();
        LocalDate fromDate = fromDatePicker != null ? fromDatePicker.getValue() : null;
        LocalDate toDate = toDatePicker != null ? toDatePicker.getValue() : null;
        if (fromDate != null && toDate != null && toDate.isBefore(fromDate)) {
            statusLabel.setText("La fecha 'Hasta' no puede ser anterior a 'Desde'.");
            return;
        }
        Instant from = fromDate != null ? fromDate.atStartOfDay(ZoneId.systemDefault()).toInstant() : null;
        Instant to = toDate != null ? toDate.atTime(LocalTime.MAX).atZone(ZoneId.systemDefault()).toInstant() : null;

        statusLabel.setText("Cargando eventos...");
        setLoading(true);
        emptyLabel.setVisible(false);
        emptyLabel.setManaged(false);

        AsyncTask.run(
                () -> catalogService.listPublicEvents(q, category, city, null, from, to, currentPage, 12),
                this::renderPage,
                err -> {
                    setLoading(false);
                    eventsFlow.getChildren().clear();
                    statusLabel.setText(err instanceof ApiException a ? a.getMessage() : "Error al cargar el catálogo.");
                }
        );
    }

    private void setLoading(boolean loading) {
        if (loadingIndicator != null) {
            loadingIndicator.setVisible(loading);
            loadingIndicator.setManaged(loading);
        }
    }

    private void renderPage(PageResult<Event> page) {
        setLoading(false);
        eventsFlow.getChildren().clear();
        this.totalPages = Math.max(1, page.getTotalPages());
        this.currentPage = page.getPage();

        pageLabel.setText("Página " + currentPage + " de " + totalPages + " (" + page.getTotalItems() + " eventos)");
        prevButton.setDisable(currentPage <= 1);
        nextButton.setDisable(currentPage >= totalPages);
        statusLabel.setText("");

        if (page.getItems().isEmpty()) {
            emptyLabel.setText("No se encontraron eventos");
            emptyLabel.setVisible(true);
            emptyLabel.setManaged(true);
            return;
        }

        for (Event ev : page.getItems()) {
            eventsFlow.getChildren().add(createEventCard(ev));
        }
    }

    private VBox createEventCard(Event ev) {
        VBox card = new VBox(10);
        card.getStyleClass().add("event-card");
        card.setPrefWidth(285);

        StackPane posterBox = new StackPane();
        posterBox.setPrefSize(253, 140);
        posterBox.setMinHeight(140);
        posterBox.setMaxHeight(140);
        posterBox.getStyleClass().add("poster-placeholder");

        Label catBadge = new Label(Formatters.categoryLabel(ev.getCategory()));
        catBadge.getStyleClass().add("badge-published");
        StackPane.setAlignment(catBadge, Pos.TOP_LEFT);
        posterBox.getChildren().add(catBadge);

        Label noPoster = new Label(ev.getTitle());
        noPoster.setWrapText(true);
        noPoster.setStyle("-fx-font-weight: bold; -fx-font-size: 14px; -fx-padding: 12;");
        posterBox.getChildren().add(0, noPoster);

        if (ev.getPosterUrl() != null && !ev.getPosterUrl().isBlank()) {
            ImageView iv = new ImageView();
            iv.setFitWidth(253);
            iv.setFitHeight(140);
            iv.setPreserveRatio(false);
            AsyncTask.run(
                    () -> catalogService.downloadPoster(ev.getPosterUrl()),
                    img -> {
                        if (img != null && !img.isError()) {
                            iv.setImage(img);
                            posterBox.getChildren().remove(noPoster);
                            posterBox.getChildren().add(0, iv);
                        }
                    },
                    err -> {}
            );
        }

        Label title = new Label(ev.getTitle());
        title.setWrapText(true);
        title.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: white;");

        Label dateLabel = new Label("Fecha: " + Formatters.formatInstant(ev.getStartsAt()));
        dateLabel.getStyleClass().add("field-label");

        String venueTxt = ev.getVenue() != null
                ? ev.getVenue().getName() + " · " + ev.getVenue().getCity()
                : "";
        Label venueLabel = new Label(venueTxt);
        venueLabel.setWrapText(true);
        venueLabel.getStyleClass().add("info-text-secondary");

        VBox spacer = new VBox();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        Button btnDetail = new Button("Ver Asientos y Boletos");
        btnDetail.setMaxWidth(Double.MAX_VALUE);
        btnDetail.getStyleClass().add("primary-button");
        btnDetail.setOnAction(e -> {
            MainLayoutController main = ViewNavigator.getMainLayoutController();
            if (main != null) {
                main.openEventDetail(ev);
            }
        });

        card.getChildren().addAll(posterBox, title, dateLabel, venueLabel, spacer, btnDetail);
        return card;
    }
}
