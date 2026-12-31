package ui.view.admin;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent.Alignment;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.BigDecimalField;
import com.vaadin.flow.component.textfield.NumberField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import enums.Ruolo;
import model.Camera;
import model.Stagione;
import service.AuthService;
import service.RoomService;
import service.SeasonService;
import service.Sessione;
import ui.components.PageHeader;
import ui.components.StatusBadge;
import ui.layout.MainLayout;
import ui.security.ProtectedView;
import ui.security.UiSession;
import ui.util.UiFeedback;
import ui.util.UiFormat;
import ui.util.UiText;

/**
 * Rates and seasons (UC-14, FR-10, FR-11): base price of every room plus the
 * seasonal periods with their multiplier.
 */
@Route(value = "admin/tariffe", layout = MainLayout.class)
@PageTitle("Hostaly | Tariffe e stagioni")
public class AdminRatesView extends ProtectedView {

    private final RoomService rooms;
    private final SeasonService seasons;

    private final Grid<Camera> roomsGrid = new Grid<>(Camera.class, false);
    private final Grid<Stagione> seasonsGrid = new Grid<>(Stagione.class, false);

    public AdminRatesView(AuthService auth, RoomService rooms, SeasonService seasons) {
        super(auth);
        this.rooms = rooms;
        this.seasons = seasons;

        add(new PageHeader("Amministrazione", "Tariffe e stagioni",
                "Modifica il prezzo base delle camere e gestisci i periodi stagionali con il loro fattore moltiplicatore."));

        Paragraph formula = new Paragraph(
                "Tariffa di una notte = prezzo base della camera x fattore della stagione attiva. "
                        + "Fuori stagione si applica il solo prezzo base.");
        formula.getStyle()
                .set("margin", "0")
                .set("font-size", "var(--lumo-font-size-s)")
                .set("color", "var(--lumo-secondary-text-color)");
        add(formula);

        add(sectionTitle("Tariffe base delle camere"));
        configureRoomsGrid();
        add(roomsGrid);

        HorizontalLayout seasonsToolbar = new HorizontalLayout();
        seasonsToolbar.setWidthFull();
        seasonsToolbar.setAlignItems(Alignment.CENTER);
        Button addSeason = new Button("Nuova stagione", VaadinIcon.PLUS.create(), event -> openSeasonForm(null));
        addSeason.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        seasonsToolbar.add(addSeason);

        add(sectionTitle("Stagioni"));
        add(seasonsToolbar);
        configureSeasonsGrid();
        add(seasonsGrid);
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

    private H2 sectionTitle(String text) {
        H2 title = new H2(text);
        title.getStyle().set("margin", "1rem 0 0").set("font-size", "var(--lumo-font-size-l)");
        return title;
    }

    private void configureRoomsGrid() {
        roomsGrid.addColumn(Camera::getNumero).setHeader("Numero").setAutoWidth(true).setFlexGrow(0);
        roomsGrid.addColumn(room -> UiText.roomTypeLabel(room.getTipologia()))
                .setHeader("Tipologia").setAutoWidth(true);
        roomsGrid.addColumn(room -> UiFormat.money(room.getPrezzoBase()))
                .setHeader("Prezzo base / notte").setAutoWidth(true);
        roomsGrid.addComponentColumn(room -> {
            Button edit = new Button("Modifica prezzo", event -> openPriceDialog(room));
            edit.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
            return edit;
        }).setHeader("Azione").setAutoWidth(true);
        roomsGrid.setAllRowsVisible(true);
    }

    private void configureSeasonsGrid() {
        seasonsGrid.addColumn(Stagione::getNome).setHeader("Nome").setAutoWidth(true);
        seasonsGrid.addColumn(season -> UiFormat.date(season.getDataInizio()))
                .setHeader("Data inizio").setAutoWidth(true);
        seasonsGrid.addColumn(season -> UiFormat.date(season.getDataFine()))
                .setHeader("Data fine").setAutoWidth(true);
        seasonsGrid.addColumn(season -> UiFormat.factor(season.getMoltiplicatore()))
                .setHeader("Fattore").setAutoWidth(true);
        seasonsGrid.addComponentColumn(this::periodBadge).setHeader("Periodo").setAutoWidth(true);
        seasonsGrid.addComponentColumn(this::seasonActions).setHeader("Azioni").setAutoWidth(true);
        seasonsGrid.setAllRowsVisible(true);
    }

    private StatusBadge periodBadge(Stagione season) {
        LocalDate today = LocalDate.now();
        if (season.getDataInizio() == null || season.getDataFine() == null) {
            return new StatusBadge("-", "contrast");
        }
        if (today.isBefore(season.getDataInizio())) {
            return new StatusBadge("Futura", "primary");
        }
        if (today.isAfter(season.getDataFine())) {
            return new StatusBadge("Conclusa", "contrast");
        }
        return new StatusBadge("In corso", "success");
    }

    private HorizontalLayout seasonActions(Stagione season) {
        Button edit = new Button("Modifica", event -> openSeasonForm(season));
        edit.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);

        Button delete = new Button("Elimina", event -> confirmDeleteSeason(season));
        delete.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL,
                ButtonVariant.LUMO_ERROR);

        HorizontalLayout actions = new HorizontalLayout(edit, delete);
        actions.setPadding(false);
        actions.setSpacing(false);
        actions.getStyle().set("gap", "0.25rem");
        return actions;
    }

    private void refresh() {
        roomsGrid.setItems(rooms.findAll());
        seasonsGrid.setItems(seasons.findAll());
    }

    private void openPriceDialog(Camera room) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Prezzo base - camera " + room.getNumero());
        dialog.setWidth("min(30rem, 92vw)");

        BigDecimalField price = new BigDecimalField("Prezzo base per notte (EUR)");
        price.setValue(room.getPrezzoBase());
        price.setWidthFull();
        price.setHelperText("La nuova tariffa si applica subito ai preventivi successivi.");
        price.setRequiredIndicatorVisible(true);

        VerticalLayout form = new VerticalLayout(price);
        form.setPadding(false);
        form.setSpacing(true);
        form.setWidthFull();
        dialog.add(form);

        Button cancel = new Button("Annulla", event -> dialog.close());
        Button save = new Button("Salva prezzo", event -> {
            BigDecimal value = price.getValue();
            if (value == null) {
                UiFeedback.warning("Inserisci il nuovo prezzo base.");
                return;
            }
            try {
                rooms.setBasePrice(UiSession.requireCurrent(), room.getId(), value);
                UiFeedback.success("Prezzo base della camera " + room.getNumero() + " aggiornato.");
                dialog.close();
                refresh();
            } catch (RuntimeException ex) {
                UiFeedback.handle(ex);
            }
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        dialog.getFooter().add(cancel, save);
        dialog.open();
    }

    private void openSeasonForm(Stagione existing) {
        boolean editing = existing != null;
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(editing ? "Modifica stagione" : "Nuova stagione");
        dialog.setWidth("min(34rem, 92vw)");

        TextField nome = new TextField("Nome stagione");
        nome.setPlaceholder("es. Alta stagione estiva");
        nome.setRequiredIndicatorVisible(true);

        DatePicker inizio = new DatePicker("Data inizio");
        inizio.setRequiredIndicatorVisible(true);
        DatePicker fine = new DatePicker("Data fine");
        fine.setRequiredIndicatorVisible(true);

        NumberField fattore = new NumberField("Fattore moltiplicatore");
        fattore.setStep(0.05);
        fattore.setMin(0.01);
        fattore.setValue(editing ? existing.getMoltiplicatore() : 1.0);
        fattore.setHelperText("Es. 1.30 per l'alta stagione, 0.85 per la bassa stagione.");
        fattore.setRequiredIndicatorVisible(true);

        if (editing) {
            nome.setValue(existing.getNome());
            inizio.setValue(existing.getDataInizio());
            fine.setValue(existing.getDataFine());
        }

        VerticalLayout form = new VerticalLayout(nome, inizio, fine, fattore);
        form.setPadding(false);
        form.setSpacing(true);
        form.setWidthFull();
        dialog.add(form);

        Button cancel = new Button("Annulla", event -> dialog.close());
        Button save = new Button(editing ? "Salva modifiche" : "Crea stagione", event -> {
            if (nome.isEmpty() || inizio.isEmpty() || fine.isEmpty() || fattore.getValue() == null) {
                UiFeedback.warning("Compila nome, date e fattore della stagione.");
                return;
            }
            try {
                Sessione session = UiSession.requireCurrent();
                double factor = fattore.getValue();
                if (editing) {
                    seasons.update(session, existing.getId(), nome.getValue(),
                            inizio.getValue(), fine.getValue(), factor);
                    UiFeedback.success("Stagione aggiornata.");
                } else {
                    Stagione created = seasons.add(session, nome.getValue(),
                            inizio.getValue(), fine.getValue(), factor);
                    UiFeedback.success("Stagione \"" + created.getNome() + "\" creata.");
                }
                dialog.close();
                refresh();
            } catch (RuntimeException ex) {
                UiFeedback.handle(ex);
            }
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        dialog.getFooter().add(cancel, save);
        dialog.open();
    }

    private void confirmDeleteSeason(Stagione season) {
        UiFeedback.confirm("Elimina stagione",
                "Vuoi eliminare la stagione \"" + season.getNome() + "\"?",
                "Elimina", true, () -> {
                    try {
                        seasons.delete(UiSession.requireCurrent(), season.getId());
                        UiFeedback.success("Stagione eliminata.");
                        refresh();
                    } catch (RuntimeException ex) {
                        UiFeedback.handle(ex);
                    }
                });
    }
}
