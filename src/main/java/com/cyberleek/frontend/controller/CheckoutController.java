package com.cyberleek.frontend.controller;

import com.cyberleek.frontend.model.Event;
import com.cyberleek.frontend.model.PurchaseResult;
import com.cyberleek.frontend.model.Reservation;
import com.cyberleek.frontend.model.ReservationItem;
import com.cyberleek.frontend.model.SessionManager;
import com.cyberleek.frontend.service.ApiException;
import com.cyberleek.frontend.service.InventoryService;
import com.cyberleek.frontend.service.PurchaseService;
import com.cyberleek.frontend.util.AsyncTask;
import com.cyberleek.frontend.util.Formatters;
import com.cyberleek.frontend.util.InputValidator;
import com.cyberleek.frontend.util.ViewNavigator;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

public class CheckoutController {
    @FXML private Label timerLabel;
    @FXML private Button cancelReservationButton;
    @FXML private Label eventInfoLabel;
    @FXML private Label reservationIdLabel;
    @FXML private VBox itemsBox;
    @FXML private Label totalLabel;
    @FXML private ComboBox<PaymentOption> paymentMethodCombo;
    @FXML private VBox customTokenBox;
    @FXML private TextField customTokenField;
    @FXML private Label statusMessageLabel;
    @FXML private Button payButton;

    private final InventoryService inventoryService = new InventoryService();
    private final PurchaseService purchaseService = new PurchaseService();

    private Reservation reservation;
    private Event event;
    private Timeline timer;
    private int secondsLeft;

    private static class PaymentOption {
        final String token;
        final String label;

        PaymentOption(String token, String label) {
            this.token = token;
            this.label = label;
        }

        @Override
        public String toString() { return label; }
    }

    @FXML
    public void initialize() {
        paymentMethodCombo.getItems().addAll(
                new PaymentOption("pm_card_visa", "Tarjeta Visa de prueba (Aprobada)"),
                new PaymentOption("pm_card_chargeDeclined", "Tarjeta de prueba (Rechazada)"),
                new PaymentOption("CUSTOM", "Otro token de método de pago...")
        );
        paymentMethodCombo.getSelectionModel().selectFirst();
    }

    public void setReservation(Reservation reservation, Event event) {
        this.reservation = reservation;
        this.event = event;

        if (event != null) {
            eventInfoLabel.setText(event.getTitle() + " · " + Formatters.formatInstant(event.getStartsAt()));
        } else {
            eventInfoLabel.setText("Evento #" + reservation.getEventId());
        }
        reservationIdLabel.setText("Reserva #" + reservation.getId());

        itemsBox.getChildren().clear();
        for (ReservationItem item : reservation.getItems()) {
            HBox row = new HBox(8);
            Label left = new Label(item.getDisplayLabel());
            left.getStyleClass().add("field-label");
            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);
            Label right = new Label(Formatters.formatMoney(item.getUnitPrice().multiply(
                    java.math.BigDecimal.valueOf(item.getQuantity()))));
            right.setStyle("-fx-text-fill: white; -fx-font-weight: bold;");
            row.getChildren().addAll(left, sp, right);
            itemsBox.getChildren().add(row);
        }

        totalLabel.setText(Formatters.formatMoney(reservation.getTotal()));
        startCountdown(reservation.getSecondsRemaining());
    }

    private void startCountdown(int initialSeconds) {
        stopTimer();
        secondsLeft = Math.max(0, initialSeconds);
        timerLabel.setText(Formatters.formatCountdown(secondsLeft));

        timer = new Timeline(new KeyFrame(Duration.seconds(1), ev -> {
            secondsLeft--;
            timerLabel.setText(Formatters.formatCountdown(secondsLeft));
            if (secondsLeft <= 0) {
                stopTimer();
                SessionManager.getInstance().setActiveReservation(null);
                Platform.runLater(() -> showInfoAndReturn(
                        "Tiempo agotado",
                        "Los 10 minutos de reserva expiraron y los asientos fueron liberados."));
            }
        }));
        timer.setCycleCount(Animation.INDEFINITE);
        timer.play();
    }

    public void stopTimer() {
        if (timer != null) {
            timer.stop();
            timer = null;
        }
    }

    @FXML
    public void onSyncTimer() {
        AsyncTask.run(
                inventoryService::getActiveReservation,
                res -> {
                    this.reservation = res;
                    startCountdown(res.getSecondsRemaining());
                    statusMessageLabel.setText("Temporizador sincronizado con el servidor.");
                },
                err -> {
                    stopTimer();
                    SessionManager.getInstance().setActiveReservation(null);
                    showInfoAndReturn("Reserva expirada", "Tu reserva ya no está activa en el servidor.");
                }
        );
    }

    @FXML
    public void onPaymentMethodChanged() {
        PaymentOption opt = paymentMethodCombo.getValue();
        boolean isCustom = opt != null && "CUSTOM".equals(opt.token);
        customTokenBox.setVisible(isCustom);
        customTokenBox.setManaged(isCustom);
    }

    @FXML
    public void onPay() {
        if (reservation == null) return;
        PaymentOption opt = paymentMethodCombo.getValue();
        String token = (opt != null && "CUSTOM".equals(opt.token))
                ? customTokenField.getText().trim()
                : (opt != null ? opt.token : "pm_card_visa");

        if (!InputValidator.isWithinLength(token, 1, 255)) {
            statusMessageLabel.setText("Ingresa un token de método de pago válido (1 a 255 caracteres).");
            return;
        }

        payButton.setDisable(true);
        cancelReservationButton.setDisable(true);
        statusMessageLabel.setText("Procesando pago...");

        AsyncTask.run(
                () -> purchaseService.pay(reservation.getId(), token),
                this::onPaymentSucceeded,
                err -> {
                    cancelReservationButton.setDisable(false);
                    if (err instanceof ApiException apiEx) {
                        handlePaymentError(apiEx);
                    } else {
                        payButton.setDisable(false);
                        statusMessageLabel.setText("No hubo respuesta del servidor de pagos.");
                    }
                }
        );
    }

    private void onPaymentSucceeded(PurchaseResult result) {
        stopTimer();
        SessionManager.getInstance().setActiveReservation(null);
        String money = Formatters.formatMoney(result.getPurchase().getTotal());
        String msg = "PENDING".equals(result.getTicketIssuance())
                ? "Compra exitosa por " + money + ". Tus boletos están en cola de emisión."
                : "Compra exitosa por " + money + ". Boletos emitidos: " + result.getTicketIds().size();

        Alert alert = new Alert(Alert.AlertType.INFORMATION, msg);
        alert.setTitle("¡Compra Exitosa!");
        alert.setHeaderText("Pago aprobado (#" + result.getPurchase().getId() + ")");
        alert.initOwner(ViewNavigator.getPrimaryStage());
        alert.showAndWait();

        MainLayoutController main = ViewNavigator.getMainLayoutController();
        if (main != null) {
            main.openMyTickets();
        }
    }

    private void handlePaymentError(ApiException apiEx) {
        switch (apiEx.getCode()) {
            case "PAYMENT_DECLINED" -> {
                int remaining = apiEx.getDetails() != null ? apiEx.getDetails().path("attemptsRemaining").asInt(0) : 0;
                statusMessageLabel.setText(apiEx.getMessage() + ". Intentos restantes: " + remaining);
                payButton.setDisable(false);
            }
            case "PAYMENT_ATTEMPTS_EXHAUSTED", "RESERVATION_EXPIRED", "RESERVATION_NOT_ACTIVE" -> {
                stopTimer();
                SessionManager.getInstance().setActiveReservation(null);
                showInfoAndReturn("Reserva liberada", apiEx.getMessage());
            }
            case "RESERVATION_ALREADY_PAID" -> {
                stopTimer();
                SessionManager.getInstance().setActiveReservation(null);
                MainLayoutController main = ViewNavigator.getMainLayoutController();
                if (main != null) main.openMyTickets();
            }
            default -> {
                statusMessageLabel.setText(apiEx.getMessage());
                payButton.setDisable(false);
            }
        }
    }

    @FXML
    public void onCancelReservation() {
        if (reservation == null) return;
        cancelReservationButton.setDisable(true);
        payButton.setDisable(true);
        AsyncTask.run(
                () -> inventoryService.cancelReservation(reservation.getId()),
                res -> {
                    stopTimer();
                    SessionManager.getInstance().setActiveReservation(null);
                    returnToEventOrCatalog();
                },
                err -> {
                    if (err instanceof ApiException apiEx && "RESERVATION_ALREADY_CONFIRMED".equals(apiEx.getCode())) {
                        stopTimer();
                        SessionManager.getInstance().setActiveReservation(null);
                        MainLayoutController main = ViewNavigator.getMainLayoutController();
                        if (main != null) main.openMyTickets();
                    } else if (err instanceof ApiException apiEx && "RESERVATION_EXPIRED".equals(apiEx.getCode())) {
                        stopTimer();
                        SessionManager.getInstance().setActiveReservation(null);
                        showInfoAndReturn("Reserva expirada", apiEx.getMessage());
                    } else {
                        cancelReservationButton.setDisable(false);
                        payButton.setDisable(false);
                        statusMessageLabel.setText(err instanceof ApiException a
                                ? a.getMessage()
                                : "No se pudo cancelar la reserva. Intenta de nuevo.");
                    }
                }
        );
    }

    private void showInfoAndReturn(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING, message);
        alert.setTitle(title);
        alert.initOwner(ViewNavigator.getPrimaryStage());
        alert.showAndWait();
        returnToEventOrCatalog();
    }

    private void returnToEventOrCatalog() {
        MainLayoutController main = ViewNavigator.getMainLayoutController();
        if (main == null) return;
        if (event != null) {
            main.openEventDetail(event);
        } else {
            main.openView("catalog-view.fxml");
        }
    }
}
