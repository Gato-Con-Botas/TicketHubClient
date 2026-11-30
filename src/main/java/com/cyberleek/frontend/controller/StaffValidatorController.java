package com.cyberleek.frontend.controller;

import com.cyberleek.frontend.model.Event;
import com.cyberleek.frontend.service.ApiException;
import com.cyberleek.frontend.service.CatalogService;
import com.cyberleek.frontend.service.TicketService;
import com.cyberleek.frontend.util.AsyncTask;
import com.cyberleek.frontend.util.Formatters;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.VBox;

public class StaffValidatorController {
    @FXML private ComboBox<Event> eventCombo;
    @FXML private TextArea qrTokenArea;
    @FXML private Button validateButton;
    @FXML private VBox resultBanner;
    @FXML private Label resultTitleLabel;
    @FXML private Label resultDetailLabel;

    private final CatalogService catalogService = new CatalogService();
    private final TicketService ticketService = new TicketService();

    @FXML
    public void initialize() {
        onLoadAssignedEvents();
    }

    @FXML
    public void onLoadAssignedEvents() {
        AsyncTask.run(
                catalogService::listMyAssignedEvents,
                events -> {
                    eventCombo.getItems().setAll(events);
                    if (!events.isEmpty()) {
                        eventCombo.getSelectionModel().selectFirst();
                    }
                },
                err -> showRedResult("Error de carga", err instanceof ApiException a ? a.getMessage() : "No se pudieron cargar eventos asignados.")
        );
    }

    @FXML
    public void onValidate() {
        Event ev = eventCombo.getValue();
        String token = qrTokenArea.getText() == null ? "" : qrTokenArea.getText().trim();
        if (ev == null) {
            showRedResult("Sin evento", "Selecciona un evento asignado.");
            return;
        }
        if (token.isBlank()) {
            showRedResult("Token requerido", "Ingresa o escanea el qrToken del boleto.");
            return;
        }

        validateButton.setDisable(true);
        AsyncTask.run(
                () -> ticketService.validateTicket(ev.getId(), token),
                res -> {
                    validateButton.setDisable(false);
                    String seat = (res.rowLabel != null && res.seatNumber != null)
                            ? "Fila " + res.rowLabel + " · Asiento " + res.seatNumber
                            : "General";
                    showGreenResult(res.message, "Zona: " + res.zoneName + " · " + seat
                            + " · Validado: " + Formatters.formatInstant(res.usedAt));
                },
                err -> {
                    validateButton.setDisable(false);
                    if (err instanceof ApiException apiEx) {
                        String extra = "";
                        if (apiEx.getDetails() != null && apiEx.getDetails().hasNonNull("usedAt")) {
                            extra = " (Usado el: " + apiEx.getDetails().get("usedAt").asText() + ")";
                        }
                        showRedResult(apiEx.getCode(), apiEx.getMessage() + extra);
                    } else {
                        showRedResult("ERROR", "No se pudo validar contra el servidor.");
                    }
                }
        );
    }

    private void showGreenResult(String title, String detail) {
        resultBanner.getStyleClass().removeAll("banner-error");
        if (!resultBanner.getStyleClass().contains("banner-success")) {
            resultBanner.getStyleClass().add("banner-success");
        }
        resultTitleLabel.setText(title);
        resultDetailLabel.setText(detail);
        resultBanner.setVisible(true);
        resultBanner.setManaged(true);
    }

    private void showRedResult(String title, String detail) {
        resultBanner.getStyleClass().removeAll("banner-success");
        if (!resultBanner.getStyleClass().contains("banner-error")) {
            resultBanner.getStyleClass().add("banner-error");
        }
        resultTitleLabel.setText(title);
        resultDetailLabel.setText(detail);
        resultBanner.setVisible(true);
        resultBanner.setManaged(true);
    }
}
