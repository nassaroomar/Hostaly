package ui.view.gestore;

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import enums.Ruolo;
import service.AuthService;
import service.ReportService;
import service.ReportService.DashboardStats;
import ui.components.ComingSoonCard;
import ui.components.PageHeader;
import ui.components.StatCard;
import ui.layout.MainLayout;
import ui.security.ProtectedView;
import ui.security.UiSession;
import ui.util.UiFeedback;

/**
 * Reception dashboard (FR-31): today's arrivals and departures, pending
 * requests, guests in house and the state of the rooms.
 */
@Route(value = "gestore", layout = MainLayout.class)
@PageTitle("Hostaly | Reception")
public class GestoreHomeView extends ProtectedView {

    private final ReportService reports;
    private final FlexLayout stats = new FlexLayout();

    public GestoreHomeView(AuthService auth, ReportService reports) {
        super(auth);
        this.reports = reports;

        add(new PageHeader("Reception", "Dashboard operativa",
                "La situazione del giorno: arrivi, partenze, richieste e camere."));

        stats.getStyle().set("gap", "1rem").set("width", "100%");
        stats.setFlexWrap(FlexLayout.FlexWrap.WRAP);
        add(stats);

        H2 operations = new H2("Operazioni");
        operations.getStyle().set("margin", "1rem 0 0");
        add(operations);

        FlexLayout modules = new FlexLayout(
                new ComingSoonCard("Prenotazioni",
                        "Elenco, conferma, rifiuto motivato e cancellazione.", VaadinIcon.CLIPBOARD_TEXT),
                new ComingSoonCard("Check-in / Check-out",
                        "Registrazione dell'ingresso e dell'uscita con fattura.", VaadinIcon.ENTER_ARROW),
                new ComingSoonCard("Camere e housekeeping",
                        "Stato delle camere e passaggio da DA_PULIRE a DISPONIBILE.", VaadinIcon.BED),
                new ComingSoonCard("Fatture e incassi",
                        "Fatture emesse, dettaglio righe e registrazione del pagamento.", VaadinIcon.INVOICE));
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
        refreshStats();
    }

    private void refreshStats() {
        try {
            DashboardStats dashboard = reports.dashboard(UiSession.requireCurrent());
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
        } catch (RuntimeException ex) {
            UiFeedback.handle(ex);
        }
    }
}
