package ui.view.admin;

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import enums.Ruolo;
import model.Utenti;
import service.AuthService;
import ui.components.PageHeader;
import ui.components.StatusBadge;
import ui.layout.MainLayout;
import ui.security.ProtectedView;
import ui.security.UiSession;
import ui.util.UiFeedback;
import ui.util.UiText;

/**
 * Staff accounts (UC-14, FR-05): creation, editing of name and role, and
 * activation / deactivation of the ADMIN and GESTORE accounts.
 */
@Route(value = "admin/personale", layout = MainLayout.class)
@PageTitle("Hostaly | Personale")
public class AdminStaffView extends ProtectedView {

    private final Grid<Utenti> grid = new Grid<>(Utenti.class, false);

    public AdminStaffView(AuthService auth) {
        super(auth);

        add(new PageHeader("Amministrazione", "Account del personale",
                "Crea e modifica gli account dello staff, assegna il ruolo e attiva o disattiva gli accessi."));

        Paragraph note = new Paragraph(
                "Sono disponibili i ruoli Gestore / Reception e Amministratore. "
                        + "Un account disattivato non puo' accedere e le sue sessioni attive vengono chiuse.");
        note.getStyle()
                .set("margin", "0")
                .set("font-size", "var(--lumo-font-size-s)")
                .set("color", "var(--lumo-secondary-text-color)");
        add(note);

        Button addStaff = new Button("Nuovo account staff", VaadinIcon.PLUS.create(), event -> openStaffForm(null));
        addStaff.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        HorizontalLayout toolbar = new HorizontalLayout(addStaff);
        toolbar.setWidthFull();
        add(toolbar);

        configureGrid();
        add(grid);
    }

    @Override
    protected Ruolo requiredRole() {
        return Ruolo.ADMIN;
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        refreshGrid();
    }

    private void configureGrid() {
        grid.addColumn(user -> user.getFullName() == null || user.getFullName().isBlank()
                ? "-" : user.getFullName()).setHeader("Nome e cognome").setAutoWidth(true);
        grid.addColumn(Utenti::getUsername).setHeader("Username").setAutoWidth(true);
        grid.addComponentColumn(this::roleBadge).setHeader("Ruolo").setAutoWidth(true);
        grid.addComponentColumn(this::activeBadge).setHeader("Stato").setAutoWidth(true);
        grid.addComponentColumn(this::staffActions).setHeader("Azioni").setAutoWidth(true);
        grid.setAllRowsVisible(true);
    }

    private StatusBadge roleBadge(Utenti user) {
        Ruolo role = user.getRole();
        String theme = role == Ruolo.ADMIN ? "primary" : "contrast";
        return new StatusBadge(UiText.roleLabel(role), theme);
    }

    private StatusBadge activeBadge(Utenti user) {
        return user.isActive()
                ? new StatusBadge("Attivo", "success")
                : new StatusBadge("Disattivato", "error");
    }

    private HorizontalLayout staffActions(Utenti user) {
        boolean isSelf = isCurrentUser(user);

        Button edit = new Button("Modifica", event -> openStaffForm(user));
        edit.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);

        Button toggle = new Button(user.isActive() ? "Disattiva" : "Riattiva",
                event -> toggleActive(user));
        toggle.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
        if (user.isActive()) {
            toggle.addThemeVariants(ButtonVariant.LUMO_ERROR);
        }
        if (isSelf) {
            toggle.setEnabled(false);
            toggle.getElement().setAttribute("title", "Non puoi disattivare il tuo account");
        }

        HorizontalLayout actions = new HorizontalLayout(edit, toggle);
        actions.setPadding(false);
        actions.setSpacing(false);
        actions.getStyle().set("gap", "0.25rem");
        return actions;
    }

    private boolean isCurrentUser(Utenti user) {
        Long currentId = UiSession.current()
                .map(session -> session.getUser().getId())
                .orElse(null);
        return currentId != null && currentId.equals(user.getId());
    }

    private void refreshGrid() {
        grid.setItems(auth().listStaff());
    }

    private void openStaffForm(Utenti existing) {
        boolean editing = existing != null;
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(editing ? "Modifica account " + existing.getUsername() : "Nuovo account staff");
        dialog.setWidth("min(34rem, 92vw)");

        TextField fullName = new TextField("Nome e cognome");
        fullName.setRequiredIndicatorVisible(true);

        TextField username = new TextField("Username");
        username.setRequiredIndicatorVisible(true);

        PasswordField password = new PasswordField(editing ? "Nuova password (facoltativa)" : "Password");
        password.setRevealButtonVisible(false);
        password.setRequiredIndicatorVisible(!editing);

        PasswordField confirm = new PasswordField("Conferma password");
        confirm.setRevealButtonVisible(false);

        ComboBox<Ruolo> role = new ComboBox<>("Ruolo");
        role.setItems(Ruolo.GESTORE, Ruolo.ADMIN);
        role.setItemLabelGenerator(UiText::roleLabel);
        role.setRequiredIndicatorVisible(true);

        VerticalLayout form = new VerticalLayout();
        form.setPadding(false);
        form.setSpacing(true);
        form.setWidthFull();
        form.add(fullName);

        if (editing) {
            fullName.setValue(existing.getFullName() == null ? "" : existing.getFullName());
            username.setValue(existing.getUsername());
            username.setReadOnly(true);
            role.setValue(existing.getRole());
            password.setHelperText("Lascia vuoto per mantenere la password attuale.");
            confirm.setHelperText("Deve coincidere con la nuova password.");
            if (isCurrentUser(existing)) {
                role.setEnabled(false);
                role.setHelperText("Non puoi cambiare il ruolo del tuo account.");
            }
            form.add(username, role, password, confirm);
        } else {
            role.setValue(Ruolo.GESTORE);
            password.setHelperText("Almeno 4 caratteri.");
            form.add(username, password, confirm, role);
        }
        dialog.add(form);

        Button cancel = new Button("Annulla", event -> dialog.close());
        Button save = new Button(editing ? "Salva modifiche" : "Crea account", event -> {
            if (fullName.isEmpty() || (!editing && username.isEmpty()) || role.isEmpty()) {
                UiFeedback.warning("Compila i campi obbligatori.");
                return;
            }
            String pwd = password.getValue() == null ? "" : password.getValue();
            String confirmation = confirm.getValue() == null ? "" : confirm.getValue();
            if (!editing && pwd.isBlank()) {
                UiFeedback.warning("Inserisci la password del nuovo account.");
                return;
            }
            if (!pwd.equals(confirmation)) {
                UiFeedback.warning("Le password non coincidono.");
                return;
            }
            try {
                if (editing) {
                    auth().updateStaff(UiSession.requireCurrent(), existing.getId(), fullName.getValue(),
                            role.getValue(), pwd.isBlank() ? null : pwd);
                    UiFeedback.success("Account " + existing.getUsername() + " aggiornato.");
                } else {
                    Utenti created = auth().createStaff(UiSession.requireCurrent(), username.getValue(),
                            pwd, fullName.getValue(), role.getValue());
                    UiFeedback.success("Account staff \"" + created.getUsername() + "\" creato.");
                }
                dialog.close();
                refreshGrid();
            } catch (RuntimeException ex) {
                UiFeedback.handle(ex);
            }
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        dialog.getFooter().add(cancel, save);
        dialog.open();
    }

    private void toggleActive(Utenti user) {
        boolean activating = !user.isActive();
        String title = activating ? "Riattiva account" : "Disattiva account";
        String message = activating
                ? "Vuoi riattivare l'account \"" + user.getUsername() + "\"?"
                : "Vuoi disattivare l'account \"" + user.getUsername()
                        + "\"? Le sessioni attive verranno chiuse.";
        UiFeedback.confirm(title, message, activating ? "Riattiva" : "Disattiva", !activating, () -> {
            try {
                auth().setActive(UiSession.requireCurrent(), user.getId(), activating);
                UiFeedback.success("Account " + user.getUsername()
                        + (activating ? " riattivato." : " disattivato."));
                refreshGrid();
            } catch (RuntimeException ex) {
                UiFeedback.handle(ex);
            }
        });
    }
}
