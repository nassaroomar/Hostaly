package ui.view.admin;

import java.util.Map;

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import enums.Ruolo;
import enums.StatoCamera;
import enums.StatoPrenotazione;
import service.AuthService;
import service.ReportService;
import ui.components.FeatureCard;
import ui.components.PageHeader;
import ui.components.StatCard;
import ui.layout.MainLayout;
import ui.security.ProtectedView;
import ui.util.UiFeedback;
import ui.util.UiFormat;

/**
 * Admin landing page: a quick overview of rooms, bookings and outstanding
 * revenue, plus the entry points of the configuration area (UC-14, UC-15).
 */
@Route(value = "admin", layout = MainLayout.class)
@PageTitle("Hostaly | Amministrazione")
public class AdminHomeView extends ProtectedView {

    private final ReportService reports;
    private final FlexLayout stats = new FlexLayout();

    public AdminHomeView(AuthService auth, ReportService reports) {
        super(auth);
        this.reports = reports;

        add(new PageHeader("Amministrazione", "Panoramica",
                "Controlla la struttura, le prenotazioni e la configurazione dell'hotel."));

        stats.getStyle().set("gap", "1rem").set("width", "100%");
        stats.setFlexWrap(FlexLayout.FlexWrap.WRAP);
        add(stats);

        H2 configuration = new H2("Configurazione");
        configuration.getStyle().set("margin", "1rem 0 0");
        add(configuration);

        FlexLayout modules = new FlexLayout(
                new FeatureCard("Camere e manutenzione",
                        "Anagrafica camere, stato operativo e apertura della manutenzione.",
                        VaadinIcon.BED, AdminRoomsView.class),
                new FeatureCard("Stagioni e tariffe",
                        "Tariffa base, periodi stagionali e moltiplicatori di prezzo.",
                        VaadinIcon.CALENDAR, AdminRatesView.class),
                new FeatureCard("Personale",
                        "Creazione degli account Gestore/Admin, modifica ruolo e attivazione o disattivazione.",
                        VaadinIcon.USERS, AdminStaffView.class),
                new FeatureCard("Catalogo servizi",
                        "Servizi extra, prezzi, categorie e sospensione dal catalogo.",
                        VaadinIcon.COG, AdminServicesView.class),
                new FeatureCard("Report e statistiche",
                        "Occupazione, ricavi, andamento mensile e statistiche per l'amministrazione.",
                        VaadinIcon.CHART, AdminReportsView.class));
        modules.getStyle().set("gap", "1rem").set("width", "100%");
        modules.setFlexWrap(FlexLayout.FlexWrap.WRAP);
        add(modules);
    }

    @Override
    protected Ruolo requiredRole() {
        return Ruolo.ADMIN;
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        refreshStats();
    }

    private void refreshStats() {
        try {
            Map<StatoCamera, Long> roomStates = reports.roomStatusDistribution();
            long rooms = roomStates.values().stream().mapToLong(Long::longValue).sum();
            long available = roomStates.getOrDefault(StatoCamera.AVAILABLE, 0L);
            long maintenance = roomStates.getOrDefault(StatoCamera.MAINTENANCE, 0L);

            Map<StatoPrenotazione, Long> bookingStates = reports.bookingStatusCounts();
            long pending = bookingStates.getOrDefault(StatoPrenotazione.PENDING, 0L);
            long confirmed = bookingStates.getOrDefault(StatoPrenotazione.CONFIRMED, 0L);
            long inHouse = bookingStates.getOrDefault(StatoPrenotazione.CHECKED_IN, 0L);

            stats.removeAll();
            stats.add(new StatCard("Camere", String.valueOf(rooms),
                    available + " disponibili, " + maintenance + " in manutenzione", VaadinIcon.BED));
            stats.add(new StatCard("Richieste in attesa", String.valueOf(pending),
                    "Da confermare o rifiutare", VaadinIcon.CLOCK));
            stats.add(new StatCard("Prenotazioni attive", String.valueOf(confirmed + inHouse),
                    inHouse + " ospiti in casa", VaadinIcon.CALENDAR));
            stats.add(new StatCard("Da incassare", UiFormat.money(reports.outstandingRevenue()),
                    "Fatture emesse e non ancora pagate", VaadinIcon.INVOICE));
        } catch (RuntimeException ex) {
            UiFeedback.handle(ex);
        }
    }
}
