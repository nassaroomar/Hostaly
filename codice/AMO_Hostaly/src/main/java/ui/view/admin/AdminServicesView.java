package ui.view.admin;

import java.math.BigDecimal;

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
import com.vaadin.flow.component.textfield.BigDecimalField;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import enums.CategoriaServizio;
import enums.Ruolo;
import model.ServizioExtra;
import service.AuthService;
import service.ServiceCatalogService;
import ui.components.PageHeader;
import ui.components.StatusBadge;
import ui.layout.MainLayout;
import ui.security.ProtectedView;
import ui.security.UiSession;
import ui.util.UiFeedback;
import ui.util.UiFormat;
import ui.util.UiText;

/**
 * Extra services catalogue (UC-14, FR-28): create and edit the services with
 * name, category, price and description, and suspend or reactivate them.
 */
@Route(value = "admin/servizi", layout = MainLayout.class)
@PageTitle("Hostaly | Catalogo servizi")
public class AdminServicesView extends ProtectedView {

    private final ServiceCatalogService catalog;

    private final Grid<ServizioExtra> grid = new Grid<>(ServizioExtra.class, false);

    public AdminServicesView(AuthService auth, ServiceCatalogService catalog) {
        super(auth);
        this.catalog = catalog;

        add(new PageHeader("Amministrazione", "Catalogo servizi",
                "Gestisci i servizi aggiuntivi del catalogo: nome, categoria, prezzo, descrizione e stato."));

        Paragraph note = new Paragraph(
                "I servizi sospesi non sono selezionabili per nuove aggiunte, ma restano validi sulle prenotazioni storiche.");
        note.getStyle()
                .set("margin", "0")
                .set("font-size", "var(--lumo-font-size-s)")
                .set("color", "var(--lumo-secondary-text-color)");
        add(note);

        Button addService = new Button("Nuovo servizio", VaadinIcon.PLUS.create(), event -> openServiceForm(null));
        addService.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        HorizontalLayout toolbar = new HorizontalLayout(addService);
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
        grid.addColumn(ServizioExtra::getNome).setHeader("Nome").setAutoWidth(true);
        grid.addColumn(service -> UiText.serviceCategoryLabel(service.getCategoria()))
                .setHeader("Categoria").setAutoWidth(true);
        grid.addColumn(service -> UiFormat.money(service.getPrezzo()))
                .setHeader("Prezzo").setAutoWidth(true);
        grid.addComponentColumn(this::activeBadge).setHeader("Stato").setAutoWidth(true);
        grid.addColumn(service -> service.getDescrizione() == null || service.getDescrizione().isBlank()
                ? "-" : service.getDescrizione()).setHeader("Descrizione");
        grid.addComponentColumn(this::serviceActions).setHeader("Azioni").setAutoWidth(true);
        grid.setAllRowsVisible(true);
    }

    private StatusBadge activeBadge(ServizioExtra service) {
        return service.isAttivo()
                ? new StatusBadge("Attivo", "success")
                : new StatusBadge("Sospeso", "contrast");
    }

    private HorizontalLayout serviceActions(ServizioExtra service) {
        Button edit = new Button("Modifica", event -> openServiceForm(service));
        edit.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);

        boolean active = service.isAttivo();
        Button toggle = new Button(active ? "Sospendi" : "Riattiva", event -> toggleActive(service));
        toggle.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
        if (active) {
            toggle.addThemeVariants(ButtonVariant.LUMO_ERROR);
        }

        HorizontalLayout actions = new HorizontalLayout(edit, toggle);
        actions.setPadding(false);
        actions.setSpacing(false);
        actions.getStyle().set("gap", "0.25rem");
        return actions;
    }

    private void refreshGrid() {
        grid.setItems(catalog.findAll());
    }

    private void openServiceForm(ServizioExtra existing) {
        boolean editing = existing != null;
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(editing ? "Modifica servizio" : "Nuovo servizio");
        dialog.setWidth("min(34rem, 92vw)");

        TextField nome = new TextField("Nome servizio");
        nome.setPlaceholder("es. Colazione buffet");
        nome.setRequiredIndicatorVisible(true);

        ComboBox<CategoriaServizio> categoria = new ComboBox<>("Categoria");
        categoria.setItems(CategoriaServizio.values());
        categoria.setItemLabelGenerator(UiText::serviceCategoryLabel);
        categoria.setRequiredIndicatorVisible(true);

        BigDecimalField prezzo = new BigDecimalField("Prezzo (EUR)");
        prezzo.setRequiredIndicatorVisible(true);

        TextArea descrizione = new TextArea("Descrizione");
        descrizione.setPlaceholder("Descrizione mostrata al cliente");

        if (editing) {
            nome.setValue(existing.getNome());
            categoria.setValue(existing.getCategoria());
            prezzo.setValue(existing.getPrezzo());
            descrizione.setValue(existing.getDescrizione() == null ? "" : existing.getDescrizione());
        } else {
            categoria.setValue(CategoriaServizio.BREAKFAST);
        }

        VerticalLayout form = new VerticalLayout(nome, categoria, prezzo, descrizione);
        form.setPadding(false);
        form.setSpacing(true);
        form.setWidthFull();
        dialog.add(form);

        Button cancel = new Button("Annulla", event -> dialog.close());
        Button save = new Button(editing ? "Salva modifiche" : "Crea servizio", event -> {
            BigDecimal price = prezzo.getValue();
            if (nome.isEmpty() || categoria.isEmpty() || price == null) {
                UiFeedback.warning("Compila nome, categoria e prezzo del servizio.");
                return;
            }
            try {
                String description = descrizione.getValue() == null || descrizione.getValue().isBlank()
                        ? null : descrizione.getValue().trim();
                if (editing) {
                    catalog.update(UiSession.requireCurrent(), existing.getId(), nome.getValue(),
                            categoria.getValue(), price, description);
                    UiFeedback.success("Servizio \"" + existing.getNome() + "\" aggiornato.");
                } else {
                    ServizioExtra created = catalog.add(UiSession.requireCurrent(), nome.getValue(),
                            categoria.getValue(), price, description);
                    UiFeedback.success("Servizio \"" + created.getNome() + "\" creato.");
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

    private void toggleActive(ServizioExtra service) {
        boolean activating = !service.isAttivo();
        String title = activating ? "Riattiva servizio" : "Sospendi servizio";
        String message = activating
                ? "Vuoi riattivare il servizio \"" + service.getNome() + "\" nel catalogo?"
                : "Vuoi sospendere il servizio \"" + service.getNome()
                        + "\"? Non sara' piu' selezionabile per nuove prenotazioni.";
        UiFeedback.confirm(title, message, activating ? "Riattiva" : "Sospendi", !activating, () -> {
            try {
                catalog.setActive(UiSession.requireCurrent(), service.getId(), activating);
                UiFeedback.success("Servizio \"" + service.getNome() + "\" "
                        + (activating ? "riattivato." : "sospeso."));
                refreshGrid();
            } catch (RuntimeException ex) {
                UiFeedback.handle(ex);
            }
        });
    }
}
