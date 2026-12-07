package com.cyberleek.frontend.controller;

import com.cyberleek.frontend.model.PageResult;
import com.cyberleek.frontend.model.Purchase;
import com.cyberleek.frontend.model.SessionManager;
import com.cyberleek.frontend.model.Ticket;
import com.cyberleek.frontend.service.ApiException;
import com.cyberleek.frontend.service.PurchaseService;
import com.cyberleek.frontend.service.TicketService;
import com.cyberleek.frontend.util.AsyncTask;
import com.cyberleek.frontend.util.Formatters;
import com.cyberleek.frontend.util.TicketPdfExporter;
import com.cyberleek.frontend.util.ViewNavigator;
import javafx.beans.property.SimpleStringProperty;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.image.ImageView;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.util.StringConverter;

import java.awt.Desktop;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class MyTicketsController {
    @FXML private ProgressIndicator loadingIndicator;
    @FXML private TabPane mainTabs;
    @FXML private ComboBox<String> ticketStatusCombo;
    @FXML private Button clearEventFilterBtn;
    @FXML private Button downloadAllPdfBtn;
    @FXML private Button ticketsPrevBtn;
    @FXML private Button ticketsNextBtn;
    @FXML private Label ticketsPageLabel;
    @FXML private Label ticketsInfoLabel;
    @FXML private VBox ticketsListBox;

    @FXML private Label purchasesInfoLabel;
    @FXML private Button viewPurchaseTicketsBtn;
    @FXML private Button purchasesPrevBtn;
    @FXML private Button purchasesNextBtn;
    @FXML private Label purchasesPageLabel;
    @FXML private TableView<Purchase> purchasesTable;
    @FXML private TableColumn<Purchase, String> colPurchaseId;
    @FXML private TableColumn<Purchase, String> colReservationId;
    @FXML private TableColumn<Purchase, String> colEventId;
    @FXML private TableColumn<Purchase, String> colTotal;
    @FXML private TableColumn<Purchase, String> colStatus;
    @FXML private TableColumn<Purchase, String> colReference;
    @FXML private TableColumn<Purchase, String> colCreatedAt;

    private final TicketService ticketService = new TicketService();
    private final PurchaseService purchaseService = new PurchaseService();

    private int ticketsPage = 1;
    private int ticketsTotalPages = 1;
    private Long ticketsEventIdFilter;
    private int purchasesPage = 1;
    private int purchasesTotalPages = 1;
    private List<Ticket> currentTickets = new ArrayList<>();

    @FXML
    public void initialize() {
        ticketStatusCombo.getItems().addAll("Todos", "VALID", "USED", "CANCELLED");
        ticketStatusCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(String v) {
                return (v == null || "Todos".equals(v)) ? "Todos los estados" : Formatters.statusLabel(v);
            }

            @Override
            public String fromString(String s) { return s; }
        });
        ticketStatusCombo.getSelectionModel().selectFirst();

        colPurchaseId.setCellValueFactory(c -> new SimpleStringProperty("#" + c.getValue().getId()));
        colReservationId.setCellValueFactory(c -> new SimpleStringProperty("#" + c.getValue().getReservationId()));
        colEventId.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getEventId())));
        colTotal.setCellValueFactory(c -> new SimpleStringProperty(Formatters.formatMoney(c.getValue().getTotal())));
        colStatus.setCellValueFactory(c -> new SimpleStringProperty(Formatters.statusLabel(c.getValue().getStatus())));
        colReference.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPaymentReference()));
        colCreatedAt.setCellValueFactory(c -> new SimpleStringProperty(Formatters.formatInstant(c.getValue().getCreatedAt())));

        purchasesTable.getSelectionModel().selectedItemProperty().addListener((obs, o, sel) -> {
            if (viewPurchaseTicketsBtn != null) {
                viewPurchaseTicketsBtn.setDisable(sel == null);
            }
        });

        onRefreshAll();
    }

    @FXML
    public void onRefreshAll() {
        loadTickets();
        loadPurchases();
    }

    @FXML
    public void onFilterTickets() {
        ticketsPage = 1;
        loadTickets();
    }

    @FXML
    public void onClearEventFilter() {
        ticketsEventIdFilter = null;
        if (clearEventFilterBtn != null) {
            clearEventFilterBtn.setVisible(false);
            clearEventFilterBtn.setManaged(false);
        }
        ticketsPage = 1;
        loadTickets();
    }

    @FXML
    public void onViewSelectedPurchaseTickets() {
        Purchase sel = purchasesTable.getSelectionModel().getSelectedItem();
        if (sel == null) return;
        ticketsEventIdFilter = sel.getEventId();
        if (clearEventFilterBtn != null) {
            clearEventFilterBtn.setVisible(true);
            clearEventFilterBtn.setManaged(true);
        }
        ticketsPage = 1;
        loadTickets();
        if (mainTabs != null) {
            mainTabs.getSelectionModel().select(0);
        }
    }

    @FXML
    public void onTicketsPrev() {
        if (ticketsPage > 1) {
            ticketsPage--;
            loadTickets();
        }
    }

    @FXML
    public void onTicketsNext() {
        if (ticketsPage < ticketsTotalPages) {
            ticketsPage++;
            loadTickets();
        }
    }

    @FXML
    public void onPurchasesPrev() {
        if (purchasesPage > 1) {
            purchasesPage--;
            loadPurchases();
        }
    }

    @FXML
    public void onPurchasesNext() {
        if (purchasesPage < purchasesTotalPages) {
            purchasesPage++;
            loadPurchases();
        }
    }

    private void loadTickets() {
        String selected = ticketStatusCombo.getValue();
        String statusFilter = (selected == null || "Todos".equals(selected)) ? null : selected;
        ticketsInfoLabel.setText("Cargando boletos...");
        setLoading(true);
        if (downloadAllPdfBtn != null) {
            downloadAllPdfBtn.setDisable(true);
        }

        AsyncTask.run(
                () -> ticketService.listMyTickets(statusFilter, ticketsEventIdFilter, ticketsPage, 10),
                this::renderTickets,
                err -> {
                    setLoading(false);
                    currentTickets.clear();
                    ticketsListBox.getChildren().clear();
                    ticketsInfoLabel.setText(err instanceof ApiException a ? a.getMessage() : "No se pudieron cargar los boletos.");
                }
        );
    }

    private void setLoading(boolean loading) {
        if (loadingIndicator != null) {
            loadingIndicator.setVisible(loading);
            loadingIndicator.setManaged(loading);
        }
    }

    private void renderTickets(PageResult<Ticket> page) {
        setLoading(false);
        ticketsListBox.getChildren().clear();
        currentTickets = new ArrayList<>(page.getItems());
        ticketsTotalPages = Math.max(1, page.getTotalPages());
        ticketsPage = page.getPage();
        ticketsPageLabel.setText("Página " + ticketsPage + " de " + ticketsTotalPages);
        ticketsPrevBtn.setDisable(ticketsPage <= 1);
        ticketsNextBtn.setDisable(ticketsPage >= ticketsTotalPages);
        if (downloadAllPdfBtn != null) {
            downloadAllPdfBtn.setDisable(currentTickets.isEmpty());
        }

        if (page.getItems().isEmpty()) {
            ticketsInfoLabel.setText("Aún no tienes boletos");
            VBox emptyBox = new VBox(12);
            emptyBox.setAlignment(Pos.CENTER);
            emptyBox.setPadding(new Insets(32));
            emptyBox.getStyleClass().add("dark-panel");
            Label emptyMsg = new Label(ticketsEventIdFilter != null
                    ? "No se encontraron boletos para el evento #" + ticketsEventIdFilter
                    : "Aún no tienes boletos");
            emptyMsg.getStyleClass().add("subtitle-label");
            Button goCatalogBtn = new Button("Ir a Cartelera");
            goCatalogBtn.getStyleClass().add("primary-button");
            goCatalogBtn.setOnAction(ev -> {
                MainLayoutController main = ViewNavigator.getMainLayoutController();
                if (main != null) main.openView("catalog-view.fxml");
            });
            emptyBox.getChildren().addAll(emptyMsg, goCatalogBtn);
            ticketsListBox.getChildren().add(emptyBox);
            return;
        }
        String prefix = ticketsEventIdFilter != null ? "(Evento #" + ticketsEventIdFilter + ") " : "";
        ticketsInfoLabel.setText(prefix + "Mostrando " + page.getItems().size() + " de " + page.getTotalItems() + " boletos.");

        for (Ticket t : page.getItems()) {
            ticketsListBox.getChildren().add(createTicketCard(t));
        }
    }

    private HBox createTicketCard(Ticket t) {
        HBox card = new HBox(18);
        card.getStyleClass().add("ticket-pane");
        card.setMaxWidth(760);

        VBox qrBox = new VBox(8);
        qrBox.setAlignment(Pos.CENTER);
        qrBox.setPrefWidth(170);
        qrBox.setPadding(new Insets(16));
        qrBox.setStyle("-fx-border-color: #dddddd; -fx-border-width: 0 1 0 0; -fx-border-style: dashed;");

        Label brand = new Label("TICKETHUB");
        brand.setStyle("-fx-font-weight: bold; -fx-text-fill: #17a2b8; -fx-font-size: 13px;");
        ImageView qrImage = new ImageView();
        qrImage.setFitWidth(120);
        qrImage.setFitHeight(120);
        qrImage.setPreserveRatio(true);

        if (t.getQrImageUrl() != null && !t.getQrImageUrl().isBlank()) {
            AsyncTask.run(
                    () -> ticketService.downloadTicketQr(t.getQrImageUrl()),
                    qrImage::setImage,
                    err -> {}
            );
        }

        Label idLbl = new Label(t.getId());
        idLbl.setWrapText(true);
        idLbl.setStyle("-fx-font-size: 9px; -fx-text-fill: #666666;");
        qrBox.getChildren().addAll(brand, qrImage, idLbl);

        VBox info = new VBox(8);
        info.setPadding(new Insets(18));
        HBox.setHgrow(info, Priority.ALWAYS);

        HBox topRow = new HBox(10);
        topRow.setAlignment(Pos.CENTER_LEFT);
        Label title = new Label(t.getEventTitle());
        title.getStyleClass().add("ticket-text-dark");
        title.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #1a1a2e;");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        Label statusBadge = new Label(Formatters.statusLabel(t.getStatus()));
        String badgeClass = switch (t.getStatus() == null ? "" : t.getStatus()) {
            case "VALID" -> "badge-valid";
            case "CANCELLED" -> "badge-cancelled";
            default -> "badge-used";
        };
        statusBadge.getStyleClass().add(badgeClass);
        topRow.getChildren().addAll(title, sp);
        if ("CANCELLED".equals(t.getEventStatus())) {
            Label eventCancelledBadge = new Label("EVENTO CANCELADO");
            eventCancelledBadge.getStyleClass().add("badge-cancelled");
            topRow.getChildren().add(eventCancelledBadge);
        }
        topRow.getChildren().add(statusBadge);

        Label dateLbl = new Label("Fecha: " + Formatters.formatInstant(t.getEventStartsAt()));
        dateLbl.setStyle("-fx-text-fill: #444444;");

        Label venueLbl = new Label("Recinto: " + t.getVenueName() + " · " + t.getEventCity());
        venueLbl.setStyle("-fx-text-fill: #444444;");

        String seatText = "Zona: " + t.getZoneName() + " · " + t.getSeatDisplay();
        if (t.getAccessGate() != null && !t.getAccessGate().isBlank()) {
            seatText += " · Puerta: " + t.getAccessGate();
        }
        Label seatLbl = new Label(seatText);
        seatLbl.setStyle("-fx-text-fill: #1a1a2e; -fx-font-weight: bold;");

        HBox actions = new HBox(10);
        Button detailBtn = new Button("Ver QR / Detalle");
        detailBtn.getStyleClass().add("primary-button");
        detailBtn.setOnAction(ev -> openTicketDetailDialog(t));
        actions.getChildren().add(detailBtn);

        Button pdfBtn = new Button("Descargar PDF");
        pdfBtn.getStyleClass().add("secondary-button");
        pdfBtn.setOnAction(ev -> exportTicketToPdfInteractive(t, pdfBtn));
        actions.getChildren().add(pdfBtn);

        if (t.getSignedToken() != null && !t.getSignedToken().isBlank()) {
            Button copyTokenBtn = new Button("Copiar Token QR");
            copyTokenBtn.getStyleClass().add("secondary-button");
            copyTokenBtn.setOnAction(ev -> {
                ClipboardContent cc = new ClipboardContent();
                cc.putString(t.getSignedToken());
                Clipboard.getSystemClipboard().setContent(cc);
                copyTokenBtn.setText("¡Copiado!");
            });
            actions.getChildren().add(copyTokenBtn);
        }

        info.getChildren().addAll(topRow, dateLbl, venueLbl, seatLbl);
        if ("USED".equals(t.getStatus()) && t.getUsedAt() != null) {
            Label usedLbl = new Label("Validado: " + Formatters.formatInstant(t.getUsedAt()));
            usedLbl.setStyle("-fx-text-fill: #7f1d1d; -fx-font-size: 12px;");
            info.getChildren().add(usedLbl);
        } else if (t.getUsedAt() != null) {
            Label usedLbl = new Label("Validado: " + Formatters.formatInstant(t.getUsedAt()));
            usedLbl.setStyle("-fx-text-fill: #7f1d1d; -fx-font-size: 12px;");
            info.getChildren().add(usedLbl);
        } else if ("CANCELLED".equals(t.getStatus())) {
            Label cancelledLbl = new Label("Este boleto fue cancelado y ya no es válido para el acceso.");
            cancelledLbl.setStyle("-fx-text-fill: #7f1d1d; -fx-font-size: 12px;");
            info.getChildren().add(cancelledLbl);
        }
        info.getChildren().add(actions);
        card.getChildren().addAll(qrBox, info);
        return card;
    }

    @FXML
    public void onDownloadAllTicketsPdf() {
        if (currentTickets.isEmpty()) return;

        DirectoryChooser dc = new DirectoryChooser();
        dc.setTitle("Selecciona la carpeta para guardar todos los boletos PDF");
        File dir = dc.showDialog(ViewNavigator.getPrimaryStage());
        if (dir == null) return;

        Path outDir = dir.toPath();
        downloadAllPdfBtn.setDisable(true);
        downloadAllPdfBtn.setText("Exportando...");
        setLoading(true);
        List<Ticket> toExport = List.copyOf(currentTickets);

        AsyncTask.run(
                () -> {
                    for (Ticket ticket : toExport) {
                        Ticket fresh = ticket;
                        try {
                            fresh = ticketService.getTicket(ticket.getId());
                        } catch (Exception ignored) {
                        }
                        byte[] qrBytes = null;
                        if (fresh.getQrImageUrl() != null && !fresh.getQrImageUrl().isBlank()) {
                            qrBytes = ticketService.downloadTicketQrBytes(fresh.getQrImageUrl());
                        }
                        String id = fresh.getId() != null ? fresh.getId() : "boleto";
                        String shortId = id.length() >= 8 ? id.substring(0, 8) : id;
                        TicketPdfExporter.exportToPdf(
                                fresh,
                                qrBytes,
                                SessionManager.getInstance().getCurrentUser(),
                                outDir.resolve("boleto-" + shortId + ".pdf")
                        );
                    }
                    return toExport.size();
                },
                count -> {
                    setLoading(false);
                    downloadAllPdfBtn.setDisable(false);
                    downloadAllPdfBtn.setText("Descargar Todos en PDF");
                    Alert ok = new Alert(Alert.AlertType.INFORMATION,
                            "Se guardaron " + count + " boletos en:\n" + outDir.toAbsolutePath());
                    ok.setTitle("PDFs Guardados");
                    ok.setHeaderText("Descarga masiva completada");
                    ok.initOwner(ViewNavigator.getPrimaryStage());
                    ok.showAndWait();
                },
                err -> {
                    setLoading(false);
                    downloadAllPdfBtn.setDisable(false);
                    downloadAllPdfBtn.setText("Descargar Todos en PDF");
                    Alert fail = new Alert(Alert.AlertType.ERROR,
                            err instanceof ApiException a ? a.getMessage() : "No se pudieron exportar todos los boletos a PDF.");
                    fail.setTitle("Error al exportar PDF");
                    fail.initOwner(ViewNavigator.getPrimaryStage());
                    fail.showAndWait();
                }
        );
    }

    private void exportTicketToPdfInteractive(Ticket ticket, Button triggerBtn) {
        FileChooser fc = new FileChooser();
        fc.setTitle("Guardar Boleto en PDF");
        String shortId = ticket.getId() != null && ticket.getId().length() >= 8
                ? ticket.getId().substring(0, 8) : "boleto";
        fc.setInitialFileName("boleto-" + shortId + ".pdf");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Documento PDF (*.pdf)", "*.pdf"));

        File file = fc.showSaveDialog(ViewNavigator.getPrimaryStage());
        if (file == null) return;

        triggerBtn.setDisable(true);
        String originalText = triggerBtn.getText();
        triggerBtn.setText("Generando...");

        AsyncTask.run(
                () -> {
                    Ticket fresh = ticket;
                    try {
                        fresh = ticketService.getTicket(ticket.getId());
                    } catch (Exception ignored) {
                    }
                    byte[] qrBytes = null;
                    if (fresh.getQrImageUrl() != null && !fresh.getQrImageUrl().isBlank()) {
                        qrBytes = ticketService.downloadTicketQrBytes(fresh.getQrImageUrl());
                    }
                    TicketPdfExporter.exportToPdf(
                            fresh, qrBytes, SessionManager.getInstance().getCurrentUser(), file.toPath());
                    return file;
                },
                savedFile -> {
                    triggerBtn.setDisable(false);
                    triggerBtn.setText(originalText);
                    Alert ok = new Alert(Alert.AlertType.INFORMATION);
                    ok.setTitle("PDF Guardado");
                    ok.setHeaderText("Tu boleto PDF se descargó correctamente");
                    ok.setContentText("Archivo: " + savedFile.getAbsolutePath());
                    ok.initOwner(ViewNavigator.getPrimaryStage());
                    ButtonType openBtn = new ButtonType("Abrir PDF");
                    ButtonType closeBtn = ButtonType.OK;
                    if (Desktop.isDesktopSupported()) {
                        ok.getButtonTypes().setAll(openBtn, closeBtn);
                    }
                    Optional<ButtonType> choice = ok.showAndWait();
                    if (choice.isPresent() && choice.get() == openBtn && Desktop.isDesktopSupported()) {
                        try {
                            Desktop.getDesktop().open(savedFile);
                        } catch (Exception ignored) {
                        }
                    }
                },
                err -> {
                    triggerBtn.setDisable(false);
                    triggerBtn.setText(originalText);
                    Alert fail = new Alert(Alert.AlertType.ERROR,
                            err instanceof ApiException a ? a.getMessage() : "No se pudo generar el PDF del boleto.");
                    fail.setTitle("Error al exportar PDF");
                    fail.initOwner(ViewNavigator.getPrimaryStage());
                    fail.showAndWait();
                }
        );
    }

    private void openTicketDetailDialog(Ticket fallback) {
        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle("Detalle de Boleto Digital");
        dialog.initOwner(ViewNavigator.getPrimaryStage());
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);

        VBox content = new VBox(12);
        content.setAlignment(Pos.CENTER);
        content.setPadding(new Insets(18));
        content.setPrefWidth(420);

        Label titleLbl = new Label(fallback.getEventTitle());
        titleLbl.getStyleClass().add("title-label-light");
        titleLbl.setWrapText(true);

        Label subLbl = new Label(fallback.getZoneName() + " · " + fallback.getSeatDisplay());
        subLbl.getStyleClass().add("subtitle-label");

        ImageView largeQr = new ImageView();
        largeQr.setFitWidth(240);
        largeQr.setFitHeight(240);
        largeQr.setPreserveRatio(true);

        Label metaLbl = new Label("Cargando información actualizada...");
        metaLbl.setWrapText(true);
        metaLbl.getStyleClass().add("info-text-secondary");

        Button pdfBtn = new Button("Descargar PDF");
        pdfBtn.getStyleClass().add("primary-button");
        pdfBtn.setOnAction(ev -> exportTicketToPdfInteractive(fallback, pdfBtn));

        content.getChildren().addAll(titleLbl, subLbl, largeQr, metaLbl, pdfBtn);
        dialog.getDialogPane().setContent(content);

        AsyncTask.run(
                () -> {
                    Ticket fresh = ticketService.getTicket(fallback.getId());
                    javafx.scene.image.Image qr = (fresh.getQrImageUrl() != null && !fresh.getQrImageUrl().isBlank())
                            ? ticketService.downloadTicketQr(fresh.getQrImageUrl())
                            : null;
                    return new Object[]{fresh, qr};
                },
                res -> {
                    Ticket fresh = (Ticket) res[0];
                    javafx.scene.image.Image qr = (javafx.scene.image.Image) res[1];
                    if (qr != null) largeQr.setImage(qr);
                    pdfBtn.setOnAction(ev -> exportTicketToPdfInteractive(fresh, pdfBtn));
                    StringBuilder sb = new StringBuilder();
                    sb.append("Estado: ").append(Formatters.statusLabel(fresh.getStatus()))
                            .append("\nEvento: ").append(Formatters.formatInstant(fresh.getEventStartsAt()))
                            .append("\nRecinto: ").append(fresh.getVenueName()).append(" · ").append(fresh.getEventCity());
                    if (fresh.getAccessGate() != null && !fresh.getAccessGate().isBlank()) {
                        sb.append("\nPuerta de acceso: ").append(fresh.getAccessGate());
                    }
                    sb.append("\nEmitido: ").append(Formatters.formatInstant(fresh.getIssuedAt()))
                            .append("\nID: ").append(fresh.getId());
                    if (fresh.getUsedAt() != null) {
                        sb.append("\nUsado el: ").append(Formatters.formatInstant(fresh.getUsedAt()));
                    }
                    metaLbl.setText(sb.toString());
                },
                err -> metaLbl.setText(err instanceof ApiException a ? a.getMessage() : "No se pudo actualizar el boleto.")
        );

        dialog.showAndWait();
    }

    private void loadPurchases() {
        purchasesInfoLabel.setText("Cargando compras...");
        AsyncTask.run(
                () -> purchaseService.listMyPurchases(purchasesPage, 20),
                page -> {
                    purchasesTotalPages = Math.max(1, page.getTotalPages());
                    purchasesPage = page.getPage();
                    purchasesPageLabel.setText("Página " + purchasesPage + " de " + purchasesTotalPages);
                    purchasesPrevBtn.setDisable(purchasesPage <= 1);
                    purchasesNextBtn.setDisable(purchasesPage >= purchasesTotalPages);
                    purchasesTable.getItems().setAll(page.getItems());
                    purchasesInfoLabel.setText("Total de compras pagadas: " + page.getTotalItems());
                },
                err -> purchasesInfoLabel.setText(err instanceof ApiException a ? a.getMessage() : "Error al cargar compras.")
        );
    }
}
