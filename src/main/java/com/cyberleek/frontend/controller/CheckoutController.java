package com.cyberleek.frontend.controller;

import com.cyberleek.frontend.model.Event;
import com.cyberleek.frontend.model.PurchaseResult;
import com.cyberleek.frontend.model.Reservation;
import com.cyberleek.frontend.model.ReservationItem;
import com.cyberleek.frontend.model.SessionManager;
import com.cyberleek.frontend.model.Ticket;
import com.cyberleek.frontend.service.ApiException;
import com.cyberleek.frontend.service.InventoryService;
import com.cyberleek.frontend.service.PurchaseService;
import com.cyberleek.frontend.service.StripeCheckoutService;
import com.cyberleek.frontend.service.TicketService;
import com.cyberleek.frontend.util.AsyncTask;
import com.cyberleek.frontend.util.Formatters;
import com.cyberleek.frontend.util.StripeConfig;
import com.cyberleek.frontend.util.TicketPdfExporter;
import com.cyberleek.frontend.util.ViewNavigator;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TextInputDialog;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.awt.Desktop;
import java.io.File;
import java.net.URI;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

public class CheckoutController {
    @FXML private Label timerLabel;
    @FXML private Button cancelReservationButton;
    @FXML private Label eventInfoLabel;
    @FXML private Label reservationIdLabel;
    @FXML private VBox itemsBox;
    @FXML private Label totalLabel;
    @FXML private Label webStatusLabel;
    @FXML private Label statusMessageLabel;
    @FXML private Button openBrowserButton;
    @FXML private Button verifyPaymentButton;
    @FXML private Button copyUrlButton;
    @FXML private Button configKeyButton;

    private final InventoryService inventoryService = new InventoryService();
    private final PurchaseService purchaseService = new PurchaseService();
    private final TicketService ticketService = new TicketService();
    private final StripeCheckoutService stripeCheckoutService = new StripeCheckoutService();

    private Reservation reservation;
    private Event event;
    private Timeline timer;
    private Timeline pollTimeline;
    private int secondsLeft;
    private StripeCheckoutService.CheckoutSession activeSession;
    private final AtomicBoolean pollInFlight = new AtomicBoolean(false);
    private final AtomicBoolean paymentFinalized = new AtomicBoolean(false);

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
        activeSession = null;
        paymentFinalized.set(false);
        pollInFlight.set(false);
        startCountdown(reservation.getSecondsRemaining());

        if (secondsLeft > 0) {
            startStripeHostedCheckout(true);
        }
    }

    private void startStripeHostedCheckout(boolean promptIfMissing) {
        stopPolling();
        String sk = StripeConfig.getSecretKey();
        if (sk == null) {
            setSessionButtonsDisabled(true);
            webStatusLabel.setText("Falta configurar tu clave secreta de prueba de Stripe (sk_test_...) para generar la sesión oficial de pago.");
            if (promptIfMissing) {
                Platform.runLater(this::promptAndSaveSecretKey);
            }
            return;
        }

        setSessionButtonsDisabled(true);
        webStatusLabel.setText("Generando sesión oficial de pago en Stripe Checkout...");
        statusMessageLabel.setText("");

        AsyncTask.run(
                () -> stripeCheckoutService.createSession(sk, reservation, event, SessionManager.getInstance().getCurrentUser()),
                session -> {
                    activeSession = session;
                    setSessionButtonsDisabled(false);
                    webStatusLabel.setText("Se abrió la página oficial de Stripe (checkout.stripe.com) en tu navegador. "
                            + "Completa ahí el formulario de tarjeta; la confirmación se detectará automáticamente.");
                    statusMessageLabel.setText("");
                    openBrowser(session.getUrl());
                    startPolling();
                },
                err -> {
                    openBrowserButton.setDisable(false);
                    verifyPaymentButton.setDisable(true);
                    copyUrlButton.setDisable(true);
                    webStatusLabel.setText("No se pudo conectar con Stripe para iniciar la sesión oficial de pago.");
                    statusMessageLabel.setText("Error de Stripe: " + err.getMessage());
                }
        );
    }

    private void setSessionButtonsDisabled(boolean disabled) {
        openBrowserButton.setDisable(disabled);
        verifyPaymentButton.setDisable(disabled);
        copyUrlButton.setDisable(disabled);
    }

    private void startPolling() {
        stopPolling();
        pollTimeline = new Timeline(new KeyFrame(Duration.seconds(2.5), ev -> pollStripeSession(false)));
        pollTimeline.setCycleCount(Animation.INDEFINITE);
        pollTimeline.play();
    }

    private void stopPolling() {
        if (pollTimeline != null) {
            pollTimeline.stop();
            pollTimeline = null;
        }
    }

    private void pollStripeSession(boolean userInitiated) {
        if (activeSession == null || paymentFinalized.get()) {
            return;
        }
        String sk = StripeConfig.getSecretKey();
        if (sk == null) {
            return;
        }
        if (!pollInFlight.compareAndSet(false, true)) {
            return;
        }

        String sessionId = activeSession.getId();
        AsyncTask.run(
                () -> stripeCheckoutService.getSession(sk, sessionId),
                session -> {
                    pollInFlight.set(false);
                    activeSession = session;
                    if (session.isPaid()) {
                        if (paymentFinalized.compareAndSet(false, true)) {
                            stopPolling();
                            statusMessageLabel.setText("Pago confirmado en Stripe. Emitiendo tus boletos en TicketHub...");
                            finalizePurchaseInBackend();
                        }
                    } else if (session.isExpired()) {
                        stopPolling();
                        activeSession = null;
                        verifyPaymentButton.setDisable(true);
                        copyUrlButton.setDisable(true);
                        statusMessageLabel.setText("La sesión de Stripe expiró. Pulsa 'Abrir Página Oficial de Stripe' para generar una nueva.");
                    } else if (userInitiated) {
                        statusMessageLabel.setText("Pago aún pendiente en Stripe. Completa el formulario en tu navegador y vuelve aquí.");
                    }
                },
                err -> {
                    pollInFlight.set(false);
                    if (userInitiated) {
                        statusMessageLabel.setText("No se pudo consultar Stripe en este momento: " + err.getMessage());
                    }
                }
        );
    }

    private void finalizePurchaseInBackend() {
        AsyncTask.run(
                () -> purchaseService.pay(reservation.getId(), "pm_card_visa"),
                this::onPaymentSucceeded,
                err -> {
                    if (err instanceof ApiException apiEx) {
                        switch (apiEx.getCode()) {
                            case "RESERVATION_ALREADY_PAID" -> {
                                stopTimer();
                                SessionManager.getInstance().setActiveReservation(null);
                                bringAppToFront();
                                openMyTicketsView();
                            }
                            case "PAYMENT_ATTEMPTS_EXHAUSTED", "RESERVATION_EXPIRED", "RESERVATION_NOT_ACTIVE" -> {
                                stopTimer();
                                SessionManager.getInstance().setActiveReservation(null);
                                bringAppToFront();
                                showInfoAndReturn("Reserva liberada", apiEx.getMessage());
                            }
                            default -> {
                                paymentFinalized.set(false);
                                statusMessageLabel.setText(apiEx.getMessage());
                            }
                        }
                    } else {
                        paymentFinalized.set(false);
                        statusMessageLabel.setText("Pago confirmado en Stripe, pero no hubo respuesta de TicketHub al emitir boletos. Pulsa 'Verificar Pago Ahora' para reintentar.");
                    }
                }
        );
    }

    @FXML
    public void onOpenStripeBrowser() {
        if (activeSession != null && !activeSession.isExpired() && activeSession.getUrl() != null) {
            openBrowser(activeSession.getUrl());
        } else {
            startStripeHostedCheckout(true);
        }
    }

    @FXML
    public void onVerifyPaymentNow() {
        if (activeSession == null) {
            startStripeHostedCheckout(true);
            return;
        }
        statusMessageLabel.setText("Consultando estado de tu pago en Stripe...");
        pollStripeSession(true);
    }

    @FXML
    public void onCopyCheckoutUrl() {
        if (activeSession == null || activeSession.getUrl() == null) return;
        ClipboardContent cc = new ClipboardContent();
        cc.putString(activeSession.getUrl());
        Clipboard.getSystemClipboard().setContent(cc);
        statusMessageLabel.setText("Enlace oficial de Stripe copiado al portapapeles.");
    }

    @FXML
    public void onConfigureStripeKey() {
        promptAndSaveSecretKey();
    }

    private void promptAndSaveSecretKey() {
        TextInputDialog dialog = new TextInputDialog(
                StripeConfig.getSecretKey() != null ? StripeConfig.getSecretKey() : "");
        dialog.setTitle("Clave Secreta de Stripe");
        dialog.setHeaderText("Configura tu Secret Key de Stripe (modo prueba)");
        dialog.setContentText("Pega tu clave que empieza con sk_test_... (Stripe Dashboard → Developers → API keys):");
        dialog.initOwner(ViewNavigator.getPrimaryStage());

        Optional<String> entered = dialog.showAndWait();
        if (entered.isEmpty()) return;
        String val = entered.get().trim();
        if (!StripeConfig.isValidSecretKey(val)) {
            statusMessageLabel.setText("Clave inválida: debe comenzar con sk_test_.");
            return;
        }
        StripeConfig.saveSecretKey(val);
        startStripeHostedCheckout(false);
    }

    private void openBrowser(String url) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI.create(url));
                return;
            }
        } catch (Exception ignored) {
        }
        try {
            new ProcessBuilder("cmd", "/c", "start", "", url).start();
        } catch (Exception e) {
            statusMessageLabel.setText("No se pudo abrir el navegador automáticamente. Usa 'Copiar Enlace de Pago'.");
        }
    }

    private void bringAppToFront() {
        Stage stage = ViewNavigator.getPrimaryStage();
        if (stage != null) {
            stage.setIconified(false);
            stage.toFront();
            stage.requestFocus();
        }
    }

    private void startCountdown(int initialSeconds) {
        stopTimerOnly();
        secondsLeft = Math.max(0, initialSeconds);
        timerLabel.setText(Formatters.formatCountdown(secondsLeft));
        if (secondsLeft <= 0) {
            stopPolling();
            SessionManager.getInstance().setActiveReservation(null);
            Platform.runLater(() -> showInfoAndReturn(
                    "Tiempo agotado",
                    "Tu reserva expiró y los asientos fueron liberados."));
            return;
        }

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

    private void stopTimerOnly() {
        if (timer != null) {
            timer.stop();
            timer = null;
        }
    }

    public void stopTimer() {
        stopTimerOnly();
        stopPolling();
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

    private void onPaymentSucceeded(PurchaseResult result) {
        stopTimer();
        SessionManager.getInstance().setActiveReservation(null);
        bringAppToFront();

        String money = Formatters.formatMoney(result.getPurchase().getTotal());
        boolean hasIssued = "ISSUED".equals(result.getTicketIssuance()) && !result.getTicketIds().isEmpty();
        String msg = hasIssued
                ? "Compra exitosa por " + money + ". Boletos emitidos: " + result.getTicketIds().size()
                : "Compra exitosa por " + money + ". Tus boletos están en cola de emisión; revísalos en unos segundos en 'Mis Boletos y Compras'.";

        Alert alert = new Alert(Alert.AlertType.INFORMATION, msg);
        alert.setTitle("¡Compra Exitosa!");
        alert.setHeaderText("Pago aprobado (#" + result.getPurchase().getId() + ")");
        alert.initOwner(ViewNavigator.getPrimaryStage());

        ButtonType pdfBtn = new ButtonType("Descargar Boleto PDF");
        ButtonType goTicketsBtn = new ButtonType("Ver Mis Boletos");
        if (hasIssued) {
            alert.getButtonTypes().setAll(pdfBtn, goTicketsBtn);
        } else {
            alert.getButtonTypes().setAll(goTicketsBtn);
        }

        Optional<ButtonType> choice = alert.showAndWait();
        if (hasIssued && choice.isPresent() && choice.get() == pdfBtn) {
            exportPurchasedTicketsPdf(result.getTicketIds());
            return;
        }

        openMyTicketsView();
    }

    private void exportPurchasedTicketsPdf(List<String> ticketIds) {
        Path targetDir = null;
        File singleFile = null;
        if (ticketIds.size() == 1) {
            String tid = ticketIds.get(0);
            FileChooser fc = new FileChooser();
            fc.setTitle("Guardar Boleto en PDF");
            fc.setInitialFileName("boleto-" + (tid.length() >= 8 ? tid.substring(0, 8) : tid) + ".pdf");
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Documento PDF (*.pdf)", "*.pdf"));
            singleFile = fc.showSaveDialog(ViewNavigator.getPrimaryStage());
            if (singleFile == null) {
                openMyTicketsView();
                return;
            }
        } else {
            DirectoryChooser dc = new DirectoryChooser();
            dc.setTitle("Selecciona la carpeta para guardar tus boletos PDF");
            File dir = dc.showDialog(ViewNavigator.getPrimaryStage());
            if (dir == null) {
                openMyTicketsView();
                return;
            }
            targetDir = dir.toPath();
        }

        final File chosenSingle = singleFile;
        final Path chosenDir = targetDir;
        statusMessageLabel.setText("Generando boleto(s) en PDF...");

        AsyncTask.run(
                () -> {
                    Path lastSaved = null;
                    for (String tid : ticketIds) {
                        Ticket t = ticketService.getTicket(tid);
                        byte[] qrBytes = (t.getQrImageUrl() != null && !t.getQrImageUrl().isBlank())
                                ? ticketService.downloadTicketQrBytes(t.getQrImageUrl())
                                : null;
                        Path out = chosenSingle != null
                                ? chosenSingle.toPath()
                                : chosenDir.resolve("boleto-" + (tid.length() >= 8 ? tid.substring(0, 8) : tid) + ".pdf");
                        TicketPdfExporter.exportToPdf(t, qrBytes, SessionManager.getInstance().getCurrentUser(), out);
                        lastSaved = out;
                    }
                    return lastSaved;
                },
                lastSaved -> {
                    if (lastSaved != null) {
                        Alert ok = new Alert(Alert.AlertType.INFORMATION);
                        ok.setTitle("PDF Guardado");
                        ok.setHeaderText("Boleto(s) exportado(s) en PDF");
                        ok.setContentText(ticketIds.size() == 1
                                ? "Archivo: " + lastSaved.toAbsolutePath()
                                : "Se guardaron " + ticketIds.size() + " boletos en: " + lastSaved.getParent().toAbsolutePath());
                        ok.initOwner(ViewNavigator.getPrimaryStage());
                        ButtonType openBtn = new ButtonType("Abrir PDF");
                        if (ticketIds.size() == 1 && Desktop.isDesktopSupported()) {
                            ok.getButtonTypes().setAll(openBtn, ButtonType.OK);
                        }
                        Optional<ButtonType> res = ok.showAndWait();
                        if (res.isPresent() && res.get() == openBtn && Desktop.isDesktopSupported()) {
                            try {
                                Desktop.getDesktop().open(lastSaved.toFile());
                            } catch (Exception ignored) {
                            }
                        }
                    }
                    openMyTicketsView();
                },
                err -> {
                    Alert fail = new Alert(Alert.AlertType.WARNING,
                            "Tu compra fue exitosa, pero no se pudo descargar el PDF ahora. Puedes descargarlo desde 'Mis Boletos'.");
                    fail.setTitle("Aviso");
                    fail.initOwner(ViewNavigator.getPrimaryStage());
                    fail.showAndWait();
                    openMyTicketsView();
                }
        );
    }

    private void openMyTicketsView() {
        MainLayoutController main = ViewNavigator.getMainLayoutController();
        if (main != null) {
            main.openMyTickets();
        }
    }

    @FXML
    public void onCancelReservation() {
        if (reservation == null) return;
        cancelReservationButton.setDisable(true);
        setSessionButtonsDisabled(true);
        final StripeCheckoutService.CheckoutSession sessionToExpire = activeSession;
        final String secretKey = StripeConfig.getSecretKey();
        AsyncTask.run(
                () -> {
                    var res = inventoryService.cancelReservation(reservation.getId());
                    if (sessionToExpire != null && secretKey != null) {
                        stripeCheckoutService.expireSessionQuietly(secretKey, sessionToExpire.getId());
                    }
                    return res;
                },
                res -> {
                    stopTimer();
                    SessionManager.getInstance().setActiveReservation(null);
                    returnToEventOrCatalog();
                },
                err -> {
                    if (err instanceof ApiException apiEx && "RESERVATION_ALREADY_CONFIRMED".equals(apiEx.getCode())) {
                        stopTimer();
                        SessionManager.getInstance().setActiveReservation(null);
                        openMyTicketsView();
                    } else if (err instanceof ApiException apiEx && "RESERVATION_EXPIRED".equals(apiEx.getCode())) {
                        stopTimer();
                        SessionManager.getInstance().setActiveReservation(null);
                        showInfoAndReturn("Reserva expirada", apiEx.getMessage());
                    } else {
                        cancelReservationButton.setDisable(false);
                        setSessionButtonsDisabled(activeSession == null);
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
