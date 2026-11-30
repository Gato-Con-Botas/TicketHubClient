package com.cyberleek.frontend.controller;

import com.cyberleek.frontend.model.PageResult;
import com.cyberleek.frontend.model.Purchase;
import com.cyberleek.frontend.model.Ticket;
import com.cyberleek.frontend.service.ApiException;
import com.cyberleek.frontend.service.PurchaseService;
import com.cyberleek.frontend.service.TicketService;
import com.cyberleek.frontend.util.AsyncTask;
import com.cyberleek.frontend.util.Formatters;
import javafx.beans.property.SimpleStringProperty;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.image.ImageView;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

public class MyTicketsController {
    @FXML private ComboBox<String> ticketStatusCombo;
    @FXML private Button ticketsPrevBtn;
    @FXML private Button ticketsNextBtn;
    @FXML private Label ticketsPageLabel;
    @FXML private Label ticketsInfoLabel;
    @FXML private VBox ticketsListBox;

    @FXML private Label purchasesInfoLabel;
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
    private int purchasesPage = 1;
    private int purchasesTotalPages = 1;

    @FXML
    public void initialize() {
        ticketStatusCombo.getItems().addAll("Todos", "VALID", "USED", "CANCELLED");
        ticketStatusCombo.getSelectionModel().selectFirst();

        colPurchaseId.setCellValueFactory(c -> new SimpleStringProperty("#" + c.getValue().getId()));
        colReservationId.setCellValueFactory(c -> new SimpleStringProperty("#" + c.getValue().getReservationId()));
        colEventId.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getEventId())));
        colTotal.setCellValueFactory(c -> new SimpleStringProperty(Formatters.formatMoney(c.getValue().getTotal())));
        colStatus.setCellValueFactory(c -> new SimpleStringProperty(Formatters.statusLabel(c.getValue().getStatus())));
        colReference.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPaymentReference()));
        colCreatedAt.setCellValueFactory(c -> new SimpleStringProperty(Formatters.formatInstant(c.getValue().getCreatedAt())));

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

        AsyncTask.run(
                () -> ticketService.listMyTickets(statusFilter, null, ticketsPage, 10),
                this::renderTickets,
                err -> {
                    ticketsListBox.getChildren().clear();
                    if (err instanceof ApiException apiEx && (apiEx.getStatus() == 404 || apiEx.getStatus() == 503)) {
                        ticketsInfoLabel.setText("TicketService aún no tiene implementados los endpoints de boletos en el backend ("
                                + apiEx.getStatus() + "). Puedes verificar tus compras en la pestaña 'Historial de Compras'.");
                    } else {
                        ticketsInfoLabel.setText(err instanceof ApiException a ? a.getMessage() : "No se pudieron cargar los boletos.");
                    }
                }
        );
    }

    private void renderTickets(PageResult<Ticket> page) {
        ticketsListBox.getChildren().clear();
        ticketsTotalPages = Math.max(1, page.getTotalPages());
        ticketsPage = page.getPage();
        ticketsPageLabel.setText("Página " + ticketsPage + " de " + ticketsTotalPages);
        ticketsPrevBtn.setDisable(ticketsPage <= 1);
        ticketsNextBtn.setDisable(ticketsPage >= ticketsTotalPages);

        if (page.getItems().isEmpty()) {
            ticketsInfoLabel.setText("Aún no tienes boletos.");
            return;
        }
        ticketsInfoLabel.setText("Mostrando " + page.getItems().size() + " de " + page.getTotalItems() + " boletos.");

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
        statusBadge.getStyleClass().add("VALID".equals(t.getStatus()) ? "badge-valid" : "badge-used");
        topRow.getChildren().addAll(title, sp, statusBadge);

        Label dateLbl = new Label("Fecha: " + Formatters.formatInstant(t.getEventStartsAt()));
        dateLbl.setStyle("-fx-text-fill: #444444;");

        Label venueLbl = new Label("Recinto: " + t.getVenueName() + " · " + t.getEventCity());
        venueLbl.setStyle("-fx-text-fill: #444444;");

        Label seatLbl = new Label("Zona: " + t.getZoneName() + " · " + t.getSeatDisplay());
        seatLbl.setStyle("-fx-text-fill: #1a1a2e; -fx-font-weight: bold;");

        HBox actions = new HBox(10);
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

        info.getChildren().addAll(topRow, dateLbl, venueLbl, seatLbl, actions);
        card.getChildren().addAll(qrBox, info);
        return card;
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
