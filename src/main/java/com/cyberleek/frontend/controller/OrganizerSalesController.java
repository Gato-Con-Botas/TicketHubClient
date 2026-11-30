package com.cyberleek.frontend.controller;

import com.cyberleek.frontend.model.Event;
import com.cyberleek.frontend.model.EventSales;
import com.cyberleek.frontend.service.ApiException;
import com.cyberleek.frontend.service.CatalogService;
import com.cyberleek.frontend.service.PurchaseService;
import com.cyberleek.frontend.util.AsyncTask;
import com.cyberleek.frontend.util.Formatters;
import javafx.beans.property.SimpleStringProperty;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

public class OrganizerSalesController {
    @FXML private ComboBox<Event> eventCombo;
    @FXML private Label statusLabel;
    @FXML private Label kpiPurchases;
    @FXML private Label kpiTicketsSold;
    @FXML private Label kpiRevenue;
    @FXML private Label kpiOccupancy;
    @FXML private BarChart<String, Number> zoneBarChart;
    @FXML private TableView<EventSales.DaySales> dayTable;
    @FXML private TableColumn<EventSales.DaySales, String> colDayDate;
    @FXML private TableColumn<EventSales.DaySales, String> colDayPurchases;
    @FXML private TableColumn<EventSales.DaySales, String> colDayRevenue;

    private final CatalogService catalogService = new CatalogService();
    private final PurchaseService purchaseService = new PurchaseService();

    @FXML
    public void initialize() {
        colDayDate.setCellValueFactory(c -> new SimpleStringProperty(Formatters.formatDate(c.getValue().getDate())));
        colDayPurchases.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getPurchases())));
        colDayRevenue.setCellValueFactory(c -> new SimpleStringProperty(Formatters.formatMoney(c.getValue().getRevenue())));

        AsyncTask.run(
                () -> catalogService.listOrganizerEvents(null, 1, 100),
                page -> {
                    eventCombo.getItems().setAll(page.getItems());
                    if (!page.getItems().isEmpty()) {
                        eventCombo.getSelectionModel().selectFirst();
                        onSelectEvent();
                    } else {
                        statusLabel.setText("No tienes eventos registrados.");
                    }
                },
                err -> statusLabel.setText("Error cargando tus eventos.")
        );
    }

    @FXML
    public void onSelectEvent() {
        Event ev = eventCombo.getValue();
        if (ev == null) return;
        statusLabel.setText("Consultando métricas de " + ev.getTitle() + "...");

        AsyncTask.run(
                () -> purchaseService.getEventSales(ev.getId()),
                this::renderSales,
                err -> statusLabel.setText(err instanceof ApiException a ? a.getMessage() : "Error al cargar ventas.")
        );
    }

    private void renderSales(EventSales s) {
        statusLabel.setText("");
        kpiPurchases.setText(String.valueOf(s.getPurchases()));
        kpiTicketsSold.setText(s.getTicketsSold() + " / " + s.getCapacity());
        kpiRevenue.setText(Formatters.formatMoney(s.getGrossRevenue()));
        kpiOccupancy.setText(Formatters.formatPercent(s.getOccupancyRate()));

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("Boletos vendidos");
        for (EventSales.ZoneSales zs : s.getByZone()) {
            series.getData().add(new XYChart.Data<>(zs.getName(), zs.getSold()));
        }
        zoneBarChart.getData().setAll(series);

        dayTable.getItems().setAll(s.getByDay());
    }
}
