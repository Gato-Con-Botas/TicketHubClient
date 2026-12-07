package com.cyberleek.frontend.controller;

import com.cyberleek.frontend.model.Event;
import com.cyberleek.frontend.model.EventSales;
import com.cyberleek.frontend.service.ApiException;
import com.cyberleek.frontend.service.CatalogService;
import com.cyberleek.frontend.service.PurchaseService;
import com.cyberleek.frontend.util.AsyncTask;
import com.cyberleek.frontend.util.Formatters;
import com.cyberleek.frontend.util.ViewNavigator;
import javafx.beans.property.SimpleStringProperty;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class OrganizerSalesController {
    @FXML private ComboBox<Event> eventCombo;
    @FXML private Button exportCsvButton;
    @FXML private Label statusLabel;
    @FXML private Label kpiPurchases;
    @FXML private Label kpiTicketsSold;
    @FXML private Label kpiRevenue;
    @FXML private Label kpiOccupancy;
    @FXML private BarChart<String, Number> zoneBarChart;
    @FXML private BarChart<String, Number> dayRevenueChart;
    @FXML private TableView<EventSales.ZoneSales> zoneSalesTable;
    @FXML private TableColumn<EventSales.ZoneSales, String> colZoneName;
    @FXML private TableColumn<EventSales.ZoneSales, String> colZonePrice;
    @FXML private TableColumn<EventSales.ZoneSales, String> colZoneCapacity;
    @FXML private TableColumn<EventSales.ZoneSales, String> colZoneReserved;
    @FXML private TableColumn<EventSales.ZoneSales, String> colZoneSold;
    @FXML private TableColumn<EventSales.ZoneSales, String> colZoneRevenue;
    @FXML private TableView<EventSales.DaySales> dayTable;
    @FXML private TableColumn<EventSales.DaySales, String> colDayDate;
    @FXML private TableColumn<EventSales.DaySales, String> colDayPurchases;
    @FXML private TableColumn<EventSales.DaySales, String> colDayRevenue;

    private final CatalogService catalogService = new CatalogService();
    private final PurchaseService purchaseService = new PurchaseService();
    private EventSales currentSales;
    private Event currentEvent;

    @FXML
    public void initialize() {
        colZoneName.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getName()));
        colZonePrice.setCellValueFactory(c -> new SimpleStringProperty(Formatters.formatMoney(c.getValue().getPrice())));
        colZoneCapacity.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getCapacity())));
        colZoneReserved.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getReserved())));
        colZoneSold.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getSold())));
        colZoneRevenue.setCellValueFactory(c -> new SimpleStringProperty(Formatters.formatMoney(c.getValue().getRevenue())));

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
        this.currentEvent = ev;
        this.currentSales = null;
        if (exportCsvButton != null) {
            exportCsvButton.setDisable(true);
        }
        statusLabel.setText("Consultando métricas de " + ev.getTitle() + "...");

        AsyncTask.run(
                () -> purchaseService.getEventSales(ev.getId()),
                this::renderSales,
                err -> statusLabel.setText(err instanceof ApiException a ? a.getMessage() : "Error al cargar ventas.")
        );
    }

    private void renderSales(EventSales s) {
        this.currentSales = s;
        if (exportCsvButton != null) {
            exportCsvButton.setDisable(false);
        }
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
        zoneBarChart.getData().clear();
        zoneBarChart.getData().add(series);
        zoneSalesTable.getItems().setAll(s.getByZone());

        XYChart.Series<String, Number> daySeries = new XYChart.Series<>();
        daySeries.setName("Ingresos (MXN)");
        for (EventSales.DaySales ds : s.getByDay()) {
            daySeries.getData().add(new XYChart.Data<>(Formatters.formatDate(ds.getDate()), ds.getRevenue()));
        }
        if (dayRevenueChart != null) {
            dayRevenueChart.getData().clear();
            dayRevenueChart.getData().add(daySeries);
        }

        dayTable.getItems().setAll(s.getByDay());
    }

    @FXML
    public void onExportCsv() {
        if (currentSales == null || currentEvent == null) return;
        FileChooser fc = new FileChooser();
        fc.setTitle("Exportar Reporte de Ventas (CSV)");
        fc.setInitialFileName("ventas-evento-" + currentEvent.getId() + ".csv");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Archivo CSV (*.csv)", "*.csv"));
        File file = fc.showSaveDialog(ViewNavigator.getPrimaryStage());
        if (file == null) return;

        try {
            StringBuilder csv = new StringBuilder();
            csv.append("Evento,").append(csvEscape(currentEvent.getTitle())).append("\n");
            csv.append("Compras Pagadas,").append(currentSales.getPurchases()).append("\n");
            csv.append("Boletos Vendidos,").append(currentSales.getTicketsSold()).append(" / ").append(currentSales.getCapacity()).append("\n");
            csv.append("Ingresos Brutos,").append(currentSales.getGrossRevenue()).append("\n");
            csv.append("Ocupacion,").append(Formatters.formatPercent(currentSales.getOccupancyRate())).append("\n\n");

            csv.append("Zona,Precio,Capacidad,Reservados,Vendidos,Ingresos\n");
            for (EventSales.ZoneSales z : currentSales.getByZone()) {
                csv.append(csvEscape(z.getName())).append(",")
                        .append(z.getPrice()).append(",")
                        .append(z.getCapacity()).append(",")
                        .append(z.getReserved()).append(",")
                        .append(z.getSold()).append(",")
                        .append(z.getRevenue()).append("\n");
            }

            csv.append("\nFecha (CDMX),Compras,Ingresos\n");
            for (EventSales.DaySales d : currentSales.getByDay()) {
                csv.append(Formatters.formatDate(d.getDate())).append(",")
                        .append(d.getPurchases()).append(",")
                        .append(d.getRevenue()).append("\n");
            }

            Files.writeString(file.toPath(), csv.toString(), StandardCharsets.UTF_8);
            statusLabel.setText("Reporte CSV exportado: " + file.getName());
        } catch (Exception ex) {
            Alert alert = new Alert(Alert.AlertType.ERROR, "No se pudo guardar el archivo CSV.");
            alert.setTitle("Error al exportar CSV");
            alert.initOwner(ViewNavigator.getPrimaryStage());
            alert.showAndWait();
        }
    }

    private static String csvEscape(String value) {
        if (value == null) return "";
        String escaped = value.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }
}
