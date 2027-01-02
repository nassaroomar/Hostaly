package ui.view.gestore;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import enums.Ruolo;
import enums.StatoFatura;
import enums.StatoPrenotazione;
import model.Camera;
import model.Fattura;
import model.Prenotazione;
import service.AuthService;
import service.BookingService;
import service.InvoiceService;
import service.ReportService;
import service.ReportService.DashboardStats;
import service.RoomService;
import service.Sessione;
import ui.components.FeatureCard;
import ui.components.PageHeader;
import ui.components.StatCard;
import ui.layout.MainLayout;
import ui.security.ProtectedView;
import ui.security.UiSession;
import ui.util.UiFeedback;
import ui.util.UiFormat;

/**
 * Reception dashboard (FR-31): today's arrivals and departures, pending
 * requests, guests in house, the state of the rooms and the money of the day,
 * plus the entry points of the reception area.
 */
@Route(value = "gestore", layout = MainLayout.class)
@PageTitle("Hostaly | Reception")
public class GestoreHomeView extends ProtectedView {

    private final ReportService reports;
    private final BookingService bookings;
    private final RoomService rooms;
    private final InvoiceService invoices;

    private final FlexLayout stats = new FlexLayout();
    private final Grid<Prenotazione> arrivals = new Grid<>(Prenotazione.class, false);
    private final Grid<Prenotazione> departures = new Grid<>(Prenotazione.class, false);
    private final Span arrivalsNote = new Span();
    private final Span departuresNote = new Span();

    private Map<Long, String> roomNumbers = Map.of();

    public GestoreHomeView(AuthService auth, ReportService reports, BookingService bookings,
                           RoomService rooms, InvoiceService invoices) {
        super(auth);
        this.reports = reports;
        this.bookings = bookings;
        this.rooms = rooms;
        this.invoices = invoices;

        add(new PageHeader("Reception", "Dashboard operativa",
                "La situazione del giorno: arrivi, partenze, richieste, camere e incassi."));

        stats.getStyle().set("gap", "1rem").set("width", "100%");
        stats.setFlexWrap(FlexLayout.FlexWrap.WRAP);
        add(stats);

        H2 summary = new H2("Riepilogo di oggi");
        summary.getStyle().set("margin", "1rem 0 0");
        add(summary);

        configureArrivals();
        configureDepartures();

        FlexLayout today = new FlexLayout(
                card("Arrivi di oggi", arrivalsNote, arrivals),
                card("Partenze di oggi", departuresNote, departures));
        today.setWidthFull();
        today.getStyle().set("gap", "1rem");
        today.setFlexWrap(FlexLayout.FlexWrap.WRAP);
        add(today);

        H2 operations = new H2("Operazioni");
        operations.getStyle().set("margin", "1rem 0 0");
        add(operations);

        FlexLayout modules = new FlexLayout(
                new FeatureCard("Prenotazioni",
                        "Richieste da confermare o rifiutare e prenotazione di un ospite in reception.",
                        VaadinIcon.CLIPBOARD_TEXT, GestoreBookingsView.class),
                new FeatureCard("Check-in / Check-out",
                        "Ingresso degli ospiti attesi e uscita con fattura finale.",
                        VaadinIcon.ENTER_ARROW, GestoreCheckInOutView.class),
                new FeatureCard("Camere e housekeeping",
                        "Stato delle camere e passaggio da \"Da pulire\" a \"Disponibile\".",
                        VaadinIcon.BED, GestoreRoomsView.class),
                new FeatureCard("Fatture e incassi",
                        "Fatture emesse, dettaglio righe e registrazione del pagamento.",
                        VaadinIcon.INVOICE, GestoreInvoicesView.class));
        modules.getStyle().set("gap", "1rem").set("width", "100%");
        modules.setFlexWrap(FlexLayout.FlexWrap.WRAP);
        add(modules);
    }

    @Override
    protected Ruolo requiredRole() {
        return Ruolo.GESTORE;
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        refresh();
    }

    private VerticalLayout card(String title, Span note, Grid<Prenotazione> grid) {
        H3 heading = new H3(title);
        heading.getStyle().set("margin", "0");

        note.getStyle()
                .set("font-size", "var(--lumo-font-size-s)")
                .set("color", "var(--lumo-secondary-text-color)");

        VerticalLayout box = new VerticalLayout(heading, note, grid);
        box.setPadding(true);
        box.setSpacing(true);
        box.getStyle()
                .set("flex", "1 1 26rem")
                .set("min-width", "22rem")
                .set("gap", "0.5rem")
                .set("background", "var(--lumo-base-color)")
                .set("border", "1px solid var(--lumo-contrast-10pct)")
                .set("border-radius", "var(--lumo-border-radius-l)")
                .set("box-shadow", "var(--lumo-box-shadow-xs)");
        return box;
    }

    private void configureArrivals() {
        arrivals.addColumn(Prenotazione::getNomeCliente).setHeader("Cliente").setAutoWidth(true);
        arrivals.addColumn(booking -> roomNumbers.getOrDefault(booking.getIdCamera(), "-"))
                .setHeader("Camera").setAutoWidth(true).setFlexGrow(0);
        arrivals.addColumn(booking -> UiFormat.date(booking.getCheckOut()))
                .setHeader("Partenza").setAutoWidth(true);
        arrivals.setAllRowsVisible(true);
    }

    private void configureDepartures() {
        departures.addColumn(Prenotazione::getNomeCliente).setHeader("Cliente").setAutoWidth(true);
        departures.addColumn(booking -> roomNumbers.getOrDefault(booking.getIdCamera(), "-"))
                .setHeader("Camera").setAutoWidth(true).setFlexGrow(0);
        departures.addColumn(booking -> UiFormat.date(booking.getCheckIn()))
                .setHeader("Arrivo").setAutoWidth(true);
        departures.setAllRowsVisible(true);
    }

    private void refresh() {
        try {
            Sessione session = UiSession.requireCurrent();
            LocalDate today = LocalDate.now();

            DashboardStats dashboard = reports.dashboard(session);
            List<Fattura> allInvoices = invoices.findAll();
            BigDecimal revenue = allInvoices.stream()
                    .filter(invoice -> invoice.getStato() == StatoFatura.PAID)
                    .filter(invoice -> invoice.getDataPagamento() != null
                            && today.equals(invoice.getDataPagamento().toLocalDate()))
                    .map(Fattura::getTotale)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal outstanding = allInvoices.stream()
                    .filter(invoice -> invoice.getStato() == StatoFatura.ISSUED)
                    .map(Fattura::getTotale)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            stats.removeAll();
            stats.add(new StatCard("Richieste in attesa", String.valueOf(dashboard.pendingRequests()),
                    "Da confermare o rifiutare", VaadinIcon.CLOCK));
            stats.add(new StatCard("Arrivi oggi", String.valueOf(dashboard.arrivalsToday()),
                    "Prenotazioni in arrivo", VaadinIcon.ENTER_ARROW));
            stats.add(new StatCard("Partenze oggi", String.valueOf(dashboard.departuresToday()),
                    "Ospiti in uscita", VaadinIcon.EXIT));
            stats.add(new StatCard("Ospiti in casa", String.valueOf(dashboard.guestsInHouse()),
                    "Soggiorni attivi", VaadinIcon.USERS));
            stats.add(new StatCard("Camere disponibili", String.valueOf(dashboard.availableRooms()),
                    dashboard.dirtyRooms() + " da pulire, " + dashboard.maintenanceRooms() + " in manutenzione",
                    VaadinIcon.BED));
            stats.add(new StatCard("Incasso di oggi", UiFormat.money(revenue),
                    "Fatture pagate oggi", VaadinIcon.MONEY));
            stats.add(new StatCard("Da incassare", UiFormat.money(outstanding),
                    "Fatture emesse e non pagate", VaadinIcon.INVOICE));

            List<Prenotazione> all = bookings.findAll(session);
            roomNumbers = rooms.findAll().stream()
                    .collect(Collectors.toMap(Camera::getId, Camera::getNumero, (first, second) -> first));

            List<Prenotazione> todayArrivals = all.stream()
                    .filter(booking -> today.equals(booking.getCheckIn()))
                    .filter(booking -> booking.getStato() == StatoPrenotazione.CONFIRMED
                            || booking.getStato() == StatoPrenotazione.CHECKED_IN)
                    .sorted(Comparator.comparing(Prenotazione::getNomeCliente,
                            Comparator.nullsLast(Comparator.naturalOrder())))
                    .toList();
            List<Prenotazione> todayDepartures = all.stream()
                    .filter(booking -> today.equals(booking.getCheckOut()))
                    .filter(booking -> booking.getStato() == StatoPrenotazione.CHECKED_IN
                            || booking.getStato() == StatoPrenotazione.CHECKED_OUT)
                    .sorted(Comparator.comparing(Prenotazione::getNomeCliente,
                            Comparator.nullsLast(Comparator.naturalOrder())))
                    .toList();

            arrivals.setItems(todayArrivals);
            departures.setItems(todayDepartures);
            arrivalsNote.setText(todayArrivals.isEmpty()
                    ? "Nessun arrivo previsto per oggi."
                    : todayArrivals.size() + (todayArrivals.size() == 1 ? " arrivo previsto" : " arrivi previsti"));
            departuresNote.setText(todayDepartures.isEmpty()
                    ? "Nessuna partenza prevista per oggi."
                    : todayDepartures.size()
                            + (todayDepartures.size() == 1 ? " partenza prevista" : " partenze previste"));
        } catch (RuntimeException ex) {
            UiFeedback.handle(ex);
        }
    }
}
