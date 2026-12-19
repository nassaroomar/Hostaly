package ui.view;

import java.util.Locale;
import java.util.Optional;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent.Alignment;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import model.Utenti;
import service.AccessControl;
import service.AuthService;
import service.Sessione;
import ui.security.UiSession;
import ui.util.UiFeedback;
import ui.util.UiText;

/**
 * Public entry page (SRS UI-03, UC-01, UC-02): login on the left/right card
 * and self-registration of a CLIENT account, with the demo credentials box
 * required by UI-06.
 */
@Route("")
@PageTitle("Hostaly | Accesso")
public class LoginView extends HorizontalLayout implements BeforeEnterObserver {

    private static final String EMAIL_PATTERN = "^[\\w.+-]+@[\\w-]+\\.[\\w.-]+$";

    private final AuthService auth;

    private final TextField loginUsername = new TextField("Username");
    private final PasswordField loginPassword = new PasswordField("Password");

    private final TextField registerFullName = new TextField("Nome e cognome");
    private final TextField registerUsername = new TextField("Username");
    private final EmailField registerEmail = new EmailField("Email (facoltativa)");
    private final PasswordField registerPassword = new PasswordField("Password");
    private final PasswordField registerConfirm = new PasswordField("Conferma password");

    private final VerticalLayout loginPanel = new VerticalLayout();
    private final VerticalLayout registerPanel = new VerticalLayout();
    private final Tabs tabs = new Tabs();

    public LoginView(AuthService auth) {
        this.auth = auth;
        getUI().ifPresent(ui -> ui.setLocale(Locale.ITALY));

        setSizeFull();
        setPadding(false);
        setSpacing(false);

        VerticalLayout brandPanel = buildBrandPanel();
        VerticalLayout accessPanel = buildAccessPanel();
        add(brandPanel, accessPanel);
        setFlexGrow(1, brandPanel);
        setFlexGrow(1, accessPanel);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        UiSession.current().ifPresent(stored -> {
            Optional<Sessione> live = auth.sessions().find(stored.getToken());
            if (live.isPresent()) {
                event.forwardTo(AccessControl.homeRoute(live.get().getUser().getRole()));
            } else {
                UiSession.clear();
            }
        });
    }

    // ------------------------------------------------------------------
    // Layout
    // ------------------------------------------------------------------

    private VerticalLayout buildBrandPanel() {
        VerticalLayout panel = new VerticalLayout();
        panel.setSizeFull();
        panel.setPadding(true);
        panel.setSpacing(true);
        panel.setJustifyContentMode(JustifyContentMode.CENTER);
        panel.getStyle()
                .set("background", "linear-gradient(145deg, #0d2f4f 0%, #176b87 100%)")
                .set("color", "white")
                .set("padding", "clamp(2rem, 6vw, 5rem)")
                .set("box-sizing", "border-box")
                .set("gap", "1.1rem");

        Span overline = new Span("HOSTALY  ·  HOTEL MANAGEMENT");
        overline.getStyle()
                .set("font-size", "var(--lumo-font-size-xs)")
                .set("letter-spacing", "0.14em")
                .set("font-weight", "600")
                .set("opacity", "0.8");

        H1 title = new H1("Tutto il soggiorno, in un unico posto.");
        title.getStyle()
                .set("margin", "0")
                .set("color", "white")
                .set("font-size", "clamp(2rem, 4vw, 3.2rem)")
                .set("line-height", "1.1")
                .set("max-width", "16ch");

        Paragraph subtitle = new Paragraph(
                "Prenotazioni, reception, camere, servizi extra e reportistica: "
                        + "la gestione dell'hotel in un'unica applicazione.");
        subtitle.getStyle()
                .set("margin", "0")
                .set("max-width", "46ch")
                .set("opacity", "0.9")
                .set("line-height", "1.5");

        panel.add(overline, title, subtitle);
        panel.add(feature(VaadinIcon.CALENDAR, "Disponibilita' e preventivi sempre aggiornati"));
        panel.add(feature(VaadinIcon.BED, "Check-in, check-out e stato delle camere"));
        panel.add(feature(VaadinIcon.CHART, "Report di occupazione e ricavi per l'amministrazione"));
        return panel;
    }

    private HorizontalLayout feature(VaadinIcon icon, String text) {
        Icon badge = icon.create();
        badge.setSize("18px");
        badge.getStyle().set("opacity", "0.85");

        Span label = new Span(text);
        label.getStyle().set("font-size", "var(--lumo-font-size-s)");

        HorizontalLayout row = new HorizontalLayout(badge, label);
        row.setPadding(false);
        row.setSpacing(true);
        row.setAlignItems(Alignment.CENTER);
        return row;
    }

    private VerticalLayout buildAccessPanel() {
        VerticalLayout panel = new VerticalLayout();
        panel.setSizeFull();
        panel.setPadding(true);
        panel.setSpacing(true);
        panel.setJustifyContentMode(JustifyContentMode.CENTER);
        panel.setAlignItems(Alignment.CENTER);
        panel.getStyle()
                .set("background", "var(--lumo-contrast-5pct)")
                .set("padding", "clamp(1.5rem, 5vw, 4rem)")
                .set("box-sizing", "border-box");

        VerticalLayout card = new VerticalLayout();
        card.setWidth("460px");
        card.setMaxWidth("100%");
        card.setPadding(true);
        card.setSpacing(true);
        card.getStyle()
                .set("background", "var(--lumo-base-color)")
                .set("border-radius", "var(--lumo-border-radius-l)")
                .set("box-shadow", "var(--lumo-box-shadow-m)")
                .set("gap", "0.9rem");

        H2 title = new H2("Accedi al gestionale");
        title.getStyle().set("margin", "0");

        Paragraph subtitle = new Paragraph("Inserisci le credenziali oppure crea un nuovo account cliente.");
        subtitle.getStyle()
                .set("margin", "0")
                .set("color", "var(--lumo-secondary-text-color)")
                .set("font-size", "var(--lumo-font-size-s)");

        Tab loginTab = new Tab("Accedi");
        Tab registerTab = new Tab("Registrati");
        tabs.add(loginTab, registerTab);
        tabs.setWidthFull();
        tabs.addSelectedChangeListener(event -> showPanel(tabs.getSelectedIndex()));

        buildLoginPanel();
        buildRegisterPanel();

        card.add(title, subtitle, tabs, loginPanel, registerPanel, buildDemoBox());
        panel.add(card);
        return panel;
    }

    private void buildLoginPanel() {
        loginPanel.setPadding(false);
        loginPanel.setSpacing(true);
        loginPanel.setWidthFull();

        loginUsername.setWidthFull();
        loginUsername.setPlaceholder("es. mario");
        loginPassword.setWidthFull();
        loginPassword.setRevealButtonVisible(false);

        Button login = new Button("Accedi", event -> doLogin());
        login.setWidthFull();
        login.addThemeVariants(ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_LARGE);

        loginPanel.add(loginUsername, loginPassword, login);
    }

    private void buildRegisterPanel() {
        registerPanel.setPadding(false);
        registerPanel.setSpacing(true);
        registerPanel.setWidthFull();
        registerPanel.setVisible(false);

        registerFullName.setWidthFull();
        registerFullName.setPlaceholder("es. Mario Rossi");
        registerUsername.setWidthFull();
        registerUsername.setPlaceholder("almeno 3 caratteri");
        registerEmail.setWidthFull();
        registerEmail.setPlaceholder("nome@esempio.it");
        registerPassword.setWidthFull();
        registerPassword.setHelperText("Almeno 4 caratteri");
        registerPassword.setRevealButtonVisible(false);
        registerConfirm.setWidthFull();
        registerConfirm.setRevealButtonVisible(false);

        Button register = new Button("Crea account", event -> doRegister());
        register.setWidthFull();
        register.addThemeVariants(ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_LARGE);

        registerPanel.add(registerFullName, registerUsername, registerEmail,
                registerPassword, registerConfirm, register);
    }

    private VerticalLayout buildDemoBox() {
        VerticalLayout box = new VerticalLayout();
        box.setPadding(true);
        box.setSpacing(true);
        box.getStyle()
                .set("background", "var(--lumo-contrast-5pct)")
                .set("border-radius", "var(--lumo-border-radius-m)")
                .set("gap", "0.35rem");

        Span title = new Span("Account dimostrativi");
        title.getStyle().set("font-weight", "600").set("font-size", "var(--lumo-font-size-s)");
        box.add(title);

        box.add(demoButton("Amministratore", "admin", "admin123"));
        box.add(demoButton("Gestore / Reception", "gestore", "gestore123"));
        box.add(demoButton("Cliente", "mario", "mario123"));
        return box;
    }

    private Button demoButton(String role, String username, String password) {
        Button button = new Button(role + "  ·  " + username + " / " + password,
                event -> fillDemo(username, password));
        button.setWidthFull();
        button.getStyle().set("justify-content", "flex-start");
        button.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
        return button;
    }

    // ------------------------------------------------------------------
    // Actions
    // ------------------------------------------------------------------

    private void doLogin() {
        if (!validateLogin()) {
            return;
        }
        try {
            Sessione session = auth.login(loginUsername.getValue(), loginPassword.getValue());
            UiSession.set(session);
            UiFeedback.success("Accesso effettuato. Benvenuto " + session.getUser().getFullName() + ".");
            getUI().ifPresent(ui -> ui.navigate(AccessControl.homeRoute(session.getUser().getRole())));
        } catch (RuntimeException ex) {
            UiFeedback.handle(ex);
        }
    }

    private void doRegister() {
        if (!validateRegistration()) {
            return;
        }
        try {
            Utenti created = auth.registerCliente(registerUsername.getValue(),
                    registerPassword.getValue(), registerFullName.getValue(), registerEmail.getValue());
            UiFeedback.success("Account creato per " + created.getUsername() + ". Ora puoi accedere.");
            loginUsername.setValue(created.getUsername());
            loginPassword.clear();
            clearRegistration();
            tabs.setSelectedIndex(0);
        } catch (RuntimeException ex) {
            UiFeedback.handle(ex);
        }
    }

    private void fillDemo(String username, String password) {
        tabs.setSelectedIndex(0);
        loginUsername.setValue(username);
        loginPassword.setValue(password);
        loginUsername.focus();
    }

    private void showPanel(int index) {
        boolean loginVisible = index == 0;
        loginPanel.setVisible(loginVisible);
        registerPanel.setVisible(!loginVisible);
    }

    // ------------------------------------------------------------------
    // Validation
    // ------------------------------------------------------------------

    private boolean validateLogin() {
        boolean valid = true;
        if (loginUsername.isEmpty()) {
            loginUsername.setInvalid(true);
            loginUsername.setErrorMessage("Inserisci lo username");
            valid = false;
        }
        if (loginPassword.isEmpty()) {
            loginPassword.setInvalid(true);
            loginPassword.setErrorMessage("Inserisci la password");
            valid = false;
        }
        if (!valid) {
            UiFeedback.warning("Completa i campi obbligatori prima di accedere.");
        }
        return valid;
    }

    private boolean validateRegistration() {
        boolean valid = true;
        if (registerFullName.getValue().isBlank()) {
            registerFullName.setInvalid(true);
            registerFullName.setErrorMessage("Inserisci nome e cognome");
            valid = false;
        }
        if (registerUsername.getValue().trim().length() < 3) {
            registerUsername.setInvalid(true);
            registerUsername.setErrorMessage("Lo username deve avere almeno 3 caratteri");
            valid = false;
        }
        String email = registerEmail.getValue() == null ? "" : registerEmail.getValue().trim();
        if (!email.isEmpty() && !email.matches(EMAIL_PATTERN)) {
            registerEmail.setInvalid(true);
            registerEmail.setErrorMessage("Inserisci un indirizzo email valido");
            valid = false;
        }
        if (registerPassword.getValue().length() < 4) {
            registerPassword.setInvalid(true);
            registerPassword.setErrorMessage("La password deve avere almeno 4 caratteri");
            valid = false;
        }
        if (!registerPassword.getValue().equals(registerConfirm.getValue())) {
            registerConfirm.setInvalid(true);
            registerConfirm.setErrorMessage("Le password non coincidono");
            valid = false;
        }
        if (!valid) {
            UiFeedback.warning("Controlla i dati inseriti e riprova.");
        }
        return valid;
    }

    private void clearRegistration() {
        registerFullName.clear();
        registerUsername.clear();
        registerEmail.clear();
        registerPassword.clear();
        registerConfirm.clear();
        registerFullName.setInvalid(false);
        registerUsername.setInvalid(false);
        registerEmail.setInvalid(false);
        registerPassword.setInvalid(false);
        registerConfirm.setInvalid(false);
    }
}
