package ui.view.gestore;

import java.util.List;
import java.util.Locale;

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.FlexComponent.Alignment;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import enums.Ruolo;
import enums.StatoCamera;
import model.Camera;
import service.AuthService;
import service.RoomService;
import ui.components.PageHeader;
import ui.components.StatusBadge;
import ui.layout.MainLayout;
import ui.security.ProtectedView;
import ui.security.UiSession;
import ui.util.UiFeedback;
import ui.util.UiFormat;
import ui.util.UiText;

/**
 * Housekeeping board of the reception (FR-09): the operational state of the
 * rooms, with the passage between "Da pulire" and "Disponibile".
 */
@Route(value = "gestore/camere", layout = MainLayout.class)
@PageTitle("Hostaly | Camere e housekeeping")
public class GestoreRoomsView extends ProtectedView {

    private final RoomService rooms;

    private final Grid<Camera> grid = new Grid<>(Camera.class, false);
    private final TextField search = new TextField("Cerca");
    private final ComboBox<StatoCamera> stateFilter = new ComboBox<>("Filtra per stato");
    private final Span counter = new Span();

    public GestoreRoomsView(AuthService auth, RoomService rooms) {
        super(auth);
        this.rooms = rooms;

        add(new PageHeader("Reception", "Camere e housekeeping",
                "Stato operativo delle camere: segna una camera come pulita quando torna disponibile "
                        + "e come da pulire quando l'ospite esce."));

        search.setPlaceholder("Numero camera o tipologia");
        search.setClearButtonVisible(true);
        search.addValueChangeListener(event -> refresh());

        stateFilter.setItems(StatoCamera.values());
        stateFilter.setItemLabelGenerator(UiText::roomStatusLabel);
        stateFilter.setPlaceholder("Tutti gli stati");
        stateFilter.setClearButtonVisible(true);
        stateFilter.addValueChangeListener(event -> refresh());

        counter.getStyle()
                .set("margin-left", "auto")
                .set("font-size", "var(--lumo-font-size-s)")
                .set("color", "var(--lumo-secondary-text-color)");

        HorizontalLayout toolbar = new HorizontalLayout(search, stateFilter, counter);
        toolbar.setWidthFull();
        toolbar.setWrap(true);
        toolbar.setAlignItems(Alignment.BASELINE);
        toolbar.getStyle().set("gap", "0.75rem");

        configureGrid();
        add(toolbar, grid);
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

    private void configureGrid() {
        grid.addColumn(Camera::getNumero).setHeader("Camera").setAutoWidth(true).setFlexGrow(0);
        grid.addColumn(Camera::getPiano).setHeader("Piano").setAutoWidth(true).setFlexGrow(0);
        grid.addColumn(room -> UiText.roomTypeLabel(room.getTipologia())).setHeader("Tipologia").setAutoWidth(true);
        grid.addColumn(room -> UiFormat.money(room.getPrezzoBase())).setHeader("Prezzo base").setAutoWidth(true);
        grid.addComponentColumn(this::stateBadge).setHeader("Stato").setAutoWidth(true);
        grid.addComponentColumn(this::roomActions).setHeader("Azioni").setAutoWidth(true);
        grid.setAllRowsVisible(true);
    }

    private StatusBadge stateBadge(Camera room) {
        StatoCamera stato = room.getStato();
        String theme = switch (stato) {
            case AVAILABLE -> "success";
            case OCCUPIED -> "primary";
            case TO_CLEAN -> "contrast";
            case MAINTENANCE -> "error";
        };
        return new StatusBadge(UiText.roomStatusLabel(stato), theme);
    }

    private HorizontalLayout roomActions(Camera room) {
        HorizontalLayout actions = new HorizontalLayout();
        actions.setPadding(false);
        actions.setSpacing(false);
        actions.getStyle().set("gap", "0.25rem");

        if (room.getStato() == StatoCamera.TO_CLEAN) {
            Button cleaned = new Button("Segna pulita", event -> changeState(room, true));
            cleaned.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL,
                    ButtonVariant.LUMO_SUCCESS);
            actions.add(cleaned);
        }
        if (room.getStato() == StatoCamera.AVAILABLE) {
            Button toClean = new Button("Da pulire", event -> changeState(room, false));
            toClean.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
            actions.add(toClean);
        }

        if (actions.getComponentCount() == 0) {
            Span note = new Span(room.getStato() == StatoCamera.OCCUPIED
                    ? "Si libera al check-out"
                    : "Gestita dall'amministrazione");
            note.getStyle()
                    .set("font-size", "var(--lumo-font-size-xs)")
                    .set("color", "var(--lumo-secondary-text-color)");
            actions.add(note);
        }
        return actions;
    }

    private void changeState(Camera room, boolean cleaned) {
        try {
            if (cleaned) {
                rooms.markCleaned(UiSession.requireCurrent(), room.getId());
                UiFeedback.success("Camera " + room.getNumero() + " pronta: disponibile.");
            } else {
                rooms.markToClean(UiSession.requireCurrent(), room.getId());
                UiFeedback.success("Camera " + room.getNumero() + " segnata da pulire.");
            }
            refresh();
        } catch (RuntimeException ex) {
            UiFeedback.handle(ex);
        }
    }

    private void refresh() {
        try {
            List<Camera> all = rooms.findAll();
            StatoCamera filter = stateFilter.getValue();
            String term = search.getValue() == null ? "" : search.getValue().trim().toLowerCase(Locale.ITALY);

            List<Camera> filtered = all.stream()
                    .filter(room -> filter == null || room.getStato() == filter)
                    .filter(room -> term.isEmpty()
                            || room.getNumero().toLowerCase(Locale.ITALY).contains(term)
                            || UiText.roomTypeLabel(room.getTipologia()).toLowerCase(Locale.ITALY).contains(term))
                    .toList();

            grid.setItems(filtered);
            long dirty = all.stream().filter(room -> room.getStato() == StatoCamera.TO_CLEAN).count();
            long available = all.stream().filter(room -> room.getStato() == StatoCamera.AVAILABLE).count();
            counter.setText(available + " disponibili, " + dirty + " da pulire");
        } catch (RuntimeException ex) {
            UiFeedback.handle(ex);
        }
    }
}
