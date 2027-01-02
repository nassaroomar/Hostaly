package ui.layout;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.avatar.Avatar;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent.Alignment;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.sidenav.SideNav;
import com.vaadin.flow.component.sidenav.SideNavItem;

import enums.Ruolo;
import model.Utenti;
import service.AuthService;
import service.Sessione;
import ui.security.UiSession;
import ui.util.UiFeedback;
import ui.util.UiText;
import ui.view.LoginView;
import ui.view.admin.AdminHomeView;
import ui.view.admin.AdminRatesView;
import ui.view.admin.AdminReportsView;
import ui.view.admin.AdminRoomsView;
import ui.view.admin.AdminServicesView;
import ui.view.admin.AdminStaffView;
import ui.view.client.ClientHomeView;
import ui.view.gestore.GestoreBookingsView;
import ui.view.gestore.GestoreCheckInOutView;
import ui.view.gestore.GestoreHomeView;
import ui.view.gestore.GestoreInvoicesView;
import ui.view.gestore.GestoreRoomsView;

/**
 * Single application template (SRS UI-03): top navigation bar with the user
 * identity and a role-aware side navigation. Every protected view is declared
 * with {@code layout = MainLayout.class}.
 */
public class MainLayout extends AppLayout {

    private final AuthService auth;

    public MainLayout(AuthService auth) {
        this.auth = auth;
        setPrimarySection(Section.NAVBAR);
        setI18n(new AppLayoutI18n().setDrawer("Menu di navigazione"));
        getElement().getStyle().set("min-height", "100vh");
        addToNavbar(buildNavbar());
        addToDrawer(buildDrawer());
        setDrawerOpened(true);
    }

    private HorizontalLayout buildNavbar() {
        Utenti user = UiSession.current().map(Sessione::getUser).orElse(null);

        DrawerToggle toggle = new DrawerToggle();
        toggle.setAriaLabel("Apri o chiudi il menu di navigazione");

        Span brand = new Span(UiText.APP_NAME);
        brand.getStyle()
                .set("font-weight", "700")
                .set("font-size", "var(--lumo-font-size-xl)")
                .set("letter-spacing", "-0.02em");

        Span area = new Span(user == null ? UiText.APP_SUBTITLE : UiText.areaLabel(user.getRole()));
        area.getStyle()
                .set("color", "var(--lumo-secondary-text-color)")
                .set("font-size", "var(--lumo-font-size-s)");

        Span spacer = new Span();
        HorizontalLayout navbar = new HorizontalLayout(toggle, brand, area, spacer);
        navbar.setWidthFull();
        navbar.setPadding(true);
        navbar.setSpacing(true);
        navbar.setAlignItems(Alignment.CENTER);
        navbar.expand(spacer);
        navbar.getStyle().set("gap", "0.75rem");

        if (user == null) {
            Button login = new Button("Accedi", event -> getUI().ifPresent(ui -> ui.navigate(LoginView.class)));
            login.addThemeVariants(ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_SMALL);
            navbar.add(login);
            return navbar;
        }

        Avatar avatar = new Avatar(user.getFullName());
        avatar.setName(user.getFullName());

        Span name = new Span(user.getFullName());
        name.getStyle().set("font-weight", "600");

        Span role = new Span(UiText.roleLabel(user.getRole()));
        role.getStyle()
                .set("font-size", "var(--lumo-font-size-xs)")
                .set("color", "var(--lumo-secondary-text-color)");

        VerticalLayout identity = new VerticalLayout(name, role);
        identity.setPadding(false);
        identity.setSpacing(false);
        identity.getStyle().set("gap", "0");

        HorizontalLayout userBox = new HorizontalLayout(avatar, identity);
        userBox.setPadding(false);
        userBox.setSpacing(true);
        userBox.setAlignItems(Alignment.CENTER);

        Button logout = new Button("Esci", VaadinIcon.SIGN_OUT.create(), event ->
                UiFeedback.confirm("Conferma uscita", "Vuoi terminare la sessione corrente?",
                        "Esci", false, this::logout));
        logout.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);

        navbar.add(userBox, logout);
        return navbar;
    }

    private VerticalLayout buildDrawer() {
        Utenti user = UiSession.current().map(Sessione::getUser).orElse(null);
        Ruolo role = user == null ? null : user.getRole();

        VerticalLayout drawer = new VerticalLayout();
        drawer.setSizeFull();
        drawer.setPadding(true);
        drawer.setSpacing(true);

        SideNav navigation = new SideNav();
        navigation.setLabel("Navigazione");
        if (role == null) {
            navigation.addItem(new SideNavItem("Accedi", LoginView.class));
        } else if (role == Ruolo.ADMIN) {
            navigation.addItem(new SideNavItem("Dashboard", AdminHomeView.class));
            navigation.addItem(new SideNavItem("Camere", AdminRoomsView.class));
            navigation.addItem(new SideNavItem("Tariffe e stagioni", AdminRatesView.class));
            navigation.addItem(new SideNavItem("Personale", AdminStaffView.class));
            navigation.addItem(new SideNavItem("Catalogo servizi", AdminServicesView.class));
            navigation.addItem(new SideNavItem("Report e statistiche", AdminReportsView.class));
        } else if (role == Ruolo.GESTORE) {
            navigation.addItem(new SideNavItem("Dashboard", GestoreHomeView.class));
            navigation.addItem(new SideNavItem("Prenotazioni", GestoreBookingsView.class));
            navigation.addItem(new SideNavItem("Check-in / Check-out", GestoreCheckInOutView.class));
            navigation.addItem(new SideNavItem("Camere e housekeeping", GestoreRoomsView.class));
            navigation.addItem(new SideNavItem("Fatture e incassi", GestoreInvoicesView.class));
        } else {
            navigation.addItem(new SideNavItem("Dashboard", homeView(role)));
        }
        drawer.add(navigation);

        String hintText = role == Ruolo.ADMIN
                ? "Area amministrazione: camere, tariffe, personale, servizi e report."
                : role == Ruolo.GESTORE
                        ? "Area reception: prenotazioni, check-in e check-out, camere e incassi."
                        : "Le altre sezioni dell'area saranno aggiunte nei prossimi incrementi.";
        Span hint = new Span(hintText);
        hint.getStyle()
                .set("font-size", "var(--lumo-font-size-xs)")
                .set("color", "var(--lumo-secondary-text-color)")
                .set("line-height", "1.4");
        drawer.add(hint);

        return drawer;
    }

    private Class<? extends Component> homeView(Ruolo role) {
        return switch (role) {
            case ADMIN -> AdminHomeView.class;
            case GESTORE -> GestoreHomeView.class;
            case CLIENTE -> ClientHomeView.class;
        };
    }

    private void logout() {
        UiSession.current().ifPresent(auth::logout);
        UiSession.clear();
        getUI().ifPresent(ui -> ui.navigate(LoginView.class));
    }
}
