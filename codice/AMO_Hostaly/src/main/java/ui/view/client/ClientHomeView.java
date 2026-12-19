package ui.view.client;

import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import enums.Ruolo;
import service.AuthService;
import ui.components.ComingSoonCard;
import ui.components.PageHeader;
import ui.layout.MainLayout;
import ui.security.ProtectedView;
import ui.security.UiSession;
import ui.util.UiText;

/**
 * Client landing page: the entry points of the customer experience
 * (search, bookings, extra services and invoices).
 */
@Route(value = "client", layout = MainLayout.class)
@PageTitle("Hostaly | Area cliente")
public class ClientHomeView extends ProtectedView {

    public ClientHomeView(AuthService auth) {
        super(auth);

        String fullName = UiSession.current()
                .map(session -> session.getUser().getFullName())
                .orElse("ospite");
        add(new PageHeader("Area cliente", UiText.greeting(fullName),
                "Cerca una camera, gestisci le tue prenotazioni e consulta le fatture."));

        H2 modulesTitle = new H2("Cosa vuoi fare?");
        modulesTitle.getStyle().set("margin", "1rem 0 0");
        add(modulesTitle);

        FlexLayout modules = new FlexLayout(
                new ComingSoonCard("Cerca camere",
                        "Scegli le date e la tipologia, poi invia la richiesta di prenotazione.", VaadinIcon.SEARCH),
                new ComingSoonCard("Le mie prenotazioni",
                        "Modifica le date, aggiungi servizi extra o cancella una prenotazione.", VaadinIcon.CALENDAR),
                new ComingSoonCard("Le mie fatture",
                        "Consulta le righe del soggiorno e lo stato di pagamento.", VaadinIcon.INVOICE),
                new ComingSoonCard("Profilo",
                        "I tuoi dati personali e le preferenze dell'account.", VaadinIcon.USER));
        modules.getStyle().set("gap", "1rem").set("width", "100%");
        modules.setFlexWrap(FlexLayout.FlexWrap.WRAP);
        add(modules);
    }

    @Override
    protected Ruolo requiredRole() {
        return Ruolo.CLIENTE;
    }
}
