package ui.view.admin;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent.Alignment;
import com.vaadin.flow.component.orderedlayout.FlexLayout;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import enums.Ruolo;
import enums.StatoCamera;
import enums.StatoPrenotazione;
import service.AuthService;
import service.ReportService;
import service.ReportService.MonthlyRevenue;
import service.ReportService.OccupancyReport;
import service.ReportService.RoomRevenue;
import service.Sessione;
import ui.components.BarChart;
import ui.components.PageHeader;
import ui.components.StatCard;
import ui.layout.MainLayout;
import ui.security.ProtectedView;
import ui.security.UiSession;
import ui.util.UiFeedback;
import ui.util.UiFormat;
import ui.util.UiText;

/**
 * Admin report panel (UC-15, FR-29, FR-30): revenue, occupancy and
 * statistics of the hotel, with simple explanations and charts.
 */
@Route(value = "admin/report", layout = MainLayout.class)
@PageTitle("Hostaly | Report e statistiche")
public class AdminReportsView extends ProtectedView {

    private record CountRow(String label, long count) {
    }

    private final ReportService reports;

    private final DatePicker fromDate = new DatePicker("Dal");
    private final DatePicker toDate = new DatePicker("Al");
    private final IntegerField yearField = new IntegerField("Anno del grafico mensile");

    private final FlexLayout stats = new FlexLayout();

    private final H2 monthlyTitle = new H2("Ricavi mese per mese");
    private final VerticalLayout monthlyChartBox = new VerticalLayout();
    private final Grid<MonthlyRevenue> monthlyGrid = new Grid<>(MonthlyRevenue.class, false);

    private final VerticalLayout roomRevenueChartBox = new VerticalLayout();
    private final Grid<RoomRevenue> roomRevenueGrid = new Grid<>(RoomRevenue.class, false);

    private final VerticalLayout bookingChartBox = new VerticalLayout();
    private final Grid<CountRow> bookingGrid = new Grid<>(CountRow.class, false);

    private final VerticalLayout roomStateChartBox = new VerticalLayout();
    private final Grid<CountRow> roomStateGrid = new Grid<>(CountRow.class, false);

    public AdminReportsView(AuthService auth, ReportService reports) {
        super(auth);
        this.reports = reports;

        add(new PageHeader("Amministrazione", "Report e statistiche",
                "Tutti i numeri dell'hotel spiegati in modo semplice: soldi incassati, camere occupate e prenotazioni."));

        LocalDate today = LocalDate.now();
        fromDate.setValue(today.minusDays(30));
        toDate.setValue(today);
        yearField.setValue(today.getYear());
        yearField.setMin(1);
        yearField.setMax(9999);

        Button refresh = new Button("Calcola report", VaadinIcon.REFRESH.create(), event -> refresh());
        refresh.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        HorizontalLayout toolbar = new HorizontalLayout(fromDate, toDate, yearField, refresh);
        toolbar.setWidthFull();
        toolbar.setWrap(true);
        toolbar.setAlignItems(Alignment.BASELINE);
        toolbar.getStyle().set("gap", "0.75rem");
        add(toolbar);

        add(buildLegendBox());

        stats.getStyle().set("gap", "1rem").set("width", "100%");
        stats.setFlexWrap(FlexLayout.FlexWrap.WRAP);
        add(stats);

        add(sectionTitle(monthlyTitle));
        configureChartBox(monthlyChartBox);
        configureMonthlyGrid();
        add(monthlyChartBox, monthlyGrid);

        add(sectionTitle(new H2("Ricavi per camera")));
        add(explanation("Quanto ha fatturato ogni camera in tutto il periodo."));
        configureChartBox(roomRevenueChartBox);
        configureRoomRevenueGrid();
        add(roomRevenueChartBox, roomRevenueGrid);

        VerticalLayout bookingBox = new VerticalLayout();
        bookingBox.setPadding(false);
        bookingBox.setSpacing(false);
        bookingBox.setWidthFull();
        bookingBox.getStyle().set("flex", "1 1 22rem");
        configureChartBox(bookingChartBox);
        configureBookingGrid();
        bookingBox.add(new H3("Prenotazioni per stato"),
                explanation("In attesa = da confermare; Confermata = accettata; In corso = cliente in hotel; "
                        + "Terminata = soggiorno finito; Annullata = rinunciata; Rifiutata = non accettata."),
                bookingChartBox, bookingGrid);

        VerticalLayout roomStateBox = new VerticalLayout();
        roomStateBox.setPadding(false);
        roomStateBox.setSpacing(false);
        roomStateBox.setWidthFull();
        roomStateBox.getStyle().set("flex", "1 1 22rem");
        configureChartBox(roomStateChartBox);
        configureRoomStateGrid();
        roomStateBox.add(new H3("Stato delle camere"),
                explanation("Disponibile = libera; Occupata = cliente dentro; Da pulire = serve pulizia; "
                        + "Manutenzione = chiusa per lavori."),
                roomStateChartBox, roomStateGrid);

        HorizontalLayout distributions = new HorizontalLayout(bookingBox, roomStateBox);
        distributions.setWidthFull();
        distributions.setWrap(true);
        distributions.getStyle().set("gap", "1.5rem");
        add(distributions);
    }

    @Override
    protected Ruolo requiredRole() {
        return Ruolo.ADMIN;
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        refresh();
    }

    private VerticalLayout buildLegendBox() {
        VerticalLayout box = new VerticalLayout();
        box.setPadding(true);
        box.setSpacing(false);
        box.getStyle()
                .set("gap", "0.3rem")
                .set("background", "var(--lumo-contrast-5pct)")
                .set("border-radius", "var(--lumo-border-radius-l)")
                .set("font-size", "var(--lumo-font-size-s)");

        H3 title = new H3("Come leggere questa pagina");
        title.getStyle().set("margin", "0 0 0.25rem").set("font-size", "var(--lumo-font-size-m)");
        box.add(title,
                explanation("Ricavi fatturati: tutti i soldi delle fatture emesse nel periodo scelto."),
                explanation("Da incassare: soldi di fatture emesse ma non ancora pagate. Di solito e' 0,00 EUR "
                        + "perche' il pagamento avviene subito dopo il check-out; cresce solo se un pagamento "
                        + "non e' ancora stato registrato."),
                explanation("Occupazione: quanta parte delle camere e' stata usata nel periodo. "
                        + "50% vuol dire una notte venduta su due disponibili."),
                explanation("Camere vendibili: le camere che si possono prenotare (non sono in manutenzione)."));
        return box;
    }

    private Paragraph explanation(String text) {
        Paragraph paragraph = new Paragraph(text);
        paragraph.getStyle()
                .set("margin", "0")
                .set("font-size", "var(--lumo-font-size-s)")
                .set("color", "var(--lumo-secondary-text-color)");
        return paragraph;
    }

    private H2 sectionTitle(H2 title) {
        title.getStyle().set("margin", "1rem 0 0").set("font-size", "var(--lumo-font-size-l)");
        return title;
    }

    private void configureChartBox(VerticalLayout box) {
        box.setPadding(false);
        box.setSpacing(false);
        box.setWidthFull();
    }

    private void configureMonthlyGrid() {
        monthlyGrid.addColumn(row -> UiText.monthLabel(row.month()))
                .setHeader("Mese").setAutoWidth(true);
        monthlyGrid.addColumn(MonthlyRevenue::invoiceCount)
                .setHeader("Fatture").setAutoWidth(true);
        monthlyGrid.addColumn(row -> UiFormat.money(row.revenue()))
                .setHeader("Ricavi").setAutoWidth(true);
        monthlyGrid.setAllRowsVisible(true);
    }

    private void configureRoomRevenueGrid() {
        roomRevenueGrid.addColumn(RoomRevenue::roomNumber)
                .setHeader("Camera").setAutoWidth(true);
        roomRevenueGrid.addColumn(row -> UiFormat.money(row.revenue()))
                .setHeader("Ricavi").setAutoWidth(true);
        roomRevenueGrid.setAllRowsVisible(true);
    }

    private void configureBookingGrid() {
        bookingGrid.addColumn(CountRow::label).setHeader("Stato").setAutoWidth(true);
        bookingGrid.addColumn(CountRow::count).setHeader("Prenotazioni").setAutoWidth(true);
        bookingGrid.setAllRowsVisible(true);
    }

    private void configureRoomStateGrid() {
        roomStateGrid.addColumn(CountRow::label).setHeader("Stato").setAutoWidth(true);
        roomStateGrid.addColumn(CountRow::count).setHeader("Camere").setAutoWidth(true);
        roomStateGrid.setAllRowsVisible(true);
    }

    private void refresh() {
        LocalDate from = fromDate.getValue();
        LocalDate to = toDate.getValue();
        if (from == null || to == null) {
            UiFeedback.warning("Seleziona la data iniziale e finale del periodo.");
            return;
        }
        if (!to.isAfter(from)) {
            UiFeedback.warning("La data finale deve essere successiva alla data iniziale.");
            return;
        }
        Integer yearValue = yearField.getValue();
        int year = yearValue == null ? LocalDate.now().getYear() : yearValue;

        try {
            Sessione session = UiSession.requireCurrent();
            OccupancyReport occupancy = reports.occupancy(session, from, to);
            BigDecimal revenue = reports.revenue(session, from, to);
            BigDecimal outstanding = reports.outstandingRevenue();
            List<MonthlyRevenue> monthly = reports.monthlyRevenue(session, year);
            List<RoomRevenue> byRoom = reports.revenueByRoom(session);
            Map<StatoPrenotazione, Long> bookingStates = reports.bookingStatusCounts();
            Map<StatoCamera, Long> roomStates = reports.roomStatusDistribution();

            updateStats(revenue, outstanding, occupancy, from, to);
            updateMonthly(monthly, year);
            updateRoomRevenue(byRoom);
            updateBookingStates(bookingStates);
            updateRoomStates(roomStates);
        } catch (RuntimeException ex) {
            UiFeedback.handle(ex);
        }
    }

    private void updateStats(BigDecimal revenue, BigDecimal outstanding, OccupancyReport occupancy,
                              LocalDate from, LocalDate to) {
        stats.removeAll();
        stats.add(new StatCard("Ricavi fatturati", UiFormat.money(revenue),
                "Dal " + UiFormat.date(from) + " al " + UiFormat.date(to), VaadinIcon.MONEY));
        stats.add(new StatCard("Da incassare", UiFormat.money(outstanding),
                "Fatture non ancora pagate (di solito 0,00 EUR al check-out)", VaadinIcon.WALLET));
        stats.add(new StatCard("Occupazione", UiFormat.percent(occupancy.occupancyRate()),
                occupancy.occupiedNights() + " notti vendute su " + occupancy.availableRoomNights()
                        + " disponibili", VaadinIcon.PIE_CHART));
        stats.add(new StatCard("Camere vendibili", String.valueOf(occupancy.sellableRooms()),
                "Camere che si possono prenotare (non in manutenzione)", VaadinIcon.BED));
    }

    private void updateMonthly(List<MonthlyRevenue> rows, int year) {
        monthlyTitle.setText("Ricavi mese per mese - " + year);
        List<BarChart.Bar> bars = new ArrayList<>();
        for (MonthlyRevenue row : rows) {
            bars.add(new BarChart.Bar(UiText.monthShortLabel(row.month()), row.revenue(),
                    UiFormat.money(row.revenue())));
        }
        monthlyChartBox.removeAll();
        monthlyChartBox.add(new BarChart(bars, "€"));
        monthlyGrid.setItems(rows);
    }

    private void updateRoomRevenue(List<RoomRevenue> rows) {
        List<BarChart.Bar> bars = new ArrayList<>();
        for (RoomRevenue row : rows) {
            bars.add(new BarChart.Bar(row.roomNumber(), row.revenue(),
                    UiFormat.money(row.revenue())));
        }
        roomRevenueChartBox.removeAll();
        roomRevenueChartBox.add(new BarChart(bars, "€"));
        roomRevenueGrid.setItems(rows);
    }

    private void updateBookingStates(Map<StatoPrenotazione, Long> states) {
        List<CountRow> rows = new ArrayList<>();
        List<BarChart.Bar> bars = new ArrayList<>();
        for (StatoPrenotazione stato : StatoPrenotazione.values()) {
            long count = states.getOrDefault(stato, 0L);
            String label = UiText.bookingStatusLabel(stato);
            rows.add(new CountRow(label, count));
            bars.add(new BarChart.Bar(label, BigDecimal.valueOf(count), String.valueOf(count)));
        }
        bookingChartBox.removeAll();
        bookingChartBox.add(new BarChart(bars, ""));
        bookingGrid.setItems(rows);
    }

    private void updateRoomStates(Map<StatoCamera, Long> states) {
        List<CountRow> rows = new ArrayList<>();
        List<BarChart.Bar> bars = new ArrayList<>();
        for (StatoCamera stato : StatoCamera.values()) {
            long count = states.getOrDefault(stato, 0L);
            String label = UiText.roomStatusLabel(stato);
            rows.add(new CountRow(label, count));
            bars.add(new BarChart.Bar(label, BigDecimal.valueOf(count), String.valueOf(count)));
        }
        roomStateChartBox.removeAll();
        roomStateChartBox.add(new BarChart(bars, ""));
        roomStateGrid.setItems(rows);
    }
}
