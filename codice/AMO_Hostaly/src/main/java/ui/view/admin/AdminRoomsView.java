package ui.view.admin;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent.Alignment;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.BigDecimalField;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import enums.Ruolo;
import enums.StatoCamera;
import enums.TipologiaCamera;
import model.Camera;
import service.AuthService;
import service.RoomService;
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
 * Room management (UC-13, FR-06, FR-07, FR-10): table of every room with
 * creation, editing, deletion and operational state changes.
 */
@Route(value = "admin/camere", layout = MainLayout.class)
@PageTitle("Hostaly | Camere")
public class AdminRoomsView extends ProtectedView {

    private final RoomService rooms;

    private final Grid<Camera> grid = new Grid<>(Camera.class, false);
    private final TextField search = new TextField("Cerca");
    private final ComboBox<StatoCamera> statusFilter = new ComboBox<>("Filtra per stato");
    private final Span counter = new Span();

    public AdminRoomsView(AuthService auth, RoomService rooms) {
        super(auth);
        this.rooms = rooms;

        add(new PageHeader("Amministrazione", "Gestione camere",
                "Tabella completa delle camere: crea, modifica, elimina e aggiorna lo stato operativo "
                        + "(disponibile, occupata, manutenzione, da pulire)."));

        search.setPlaceholder("Numero, tipologia o nota");
        search.setClearButtonVisible(true);
        search.addValueChangeListener(event -> refreshGrid());

        statusFilter.setItems(StatoCamera.values());
        statusFilter.setItemLabelGenerator(UiText::roomStatusLabel);
        statusFilter.setPlaceholder("Tutti gli stati");
        statusFilter.setClearButtonVisible(true);
        statusFilter.addValueChangeListener(event -> refreshGrid());

        Button addRoom = new Button("Nuova camera", VaadinIcon.PLUS.create(), event -> openRoomForm(null));
        addRoom.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        counter.getStyle()
                .set("margin-left", "auto")
                .set("font-size", "var(--lumo-font-size-s)")
                .set("color", "var(--lumo-secondary-text-color)");

        HorizontalLayout toolbar = new HorizontalLayout(search, statusFilter, addRoom, counter);
        toolbar.setWidthFull();
        toolbar.setWrap(true);
        toolbar.setAlignItems(Alignment.BASELINE);
        toolbar.getStyle().set("gap", "0.75rem");

        configureGrid();
        add(toolbar, grid);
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
        grid.addColumn(Camera::getNumero).setHeader("Numero").setAutoWidth(true).setFlexGrow(0);
        grid.addColumn(Camera::getPiano).setHeader("Piano").setAutoWidth(true).setFlexGrow(0);
        grid.addColumn(room -> UiText.roomTypeLabel(room.getTipologia()))
                .setHeader("Tipologia").setAutoWidth(true);
        grid.addColumn(room -> UiFormat.money(room.getPrezzoBase()))
                .setHeader("Prezzo base / notte").setAutoWidth(true);
        grid.addColumn(Camera::getMaxOspiti).setHeader("Max ospiti").setAutoWidth(true).setFlexGrow(0);
        grid.addComponentColumn(this::statusBadge).setHeader("Stato").setAutoWidth(true);
        grid.addColumn(room -> room.getNota() == null || room.getNota().isBlank() ? "-" : room.getNota())
                .setHeader("Nota");
        grid.addComponentColumn(this::roomActions).setHeader("Azioni").setAutoWidth(true);
        grid.setAllRowsVisible(true);
    }

    private StatusBadge statusBadge(Camera room) {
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
        Button edit = new Button("Modifica", event -> openRoomForm(room));
        edit.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);

        Button state = new Button("Stato", event -> openStatusDialog(room));
        state.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);

        Button delete = new Button("Elimina", event -> confirmDelete(room));
        delete.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL,
                ButtonVariant.LUMO_ERROR);

        HorizontalLayout actions = new HorizontalLayout(edit, state, delete);
        actions.setPadding(false);
        actions.setSpacing(false);
        actions.getStyle().set("gap", "0.25rem");
        return actions;
    }

    private void refreshGrid() {
        List<Camera> all = rooms.findAll();
        String term = search.getValue() == null ? "" : search.getValue().trim().toLowerCase(Locale.ITALY);
        StatoCamera filter = statusFilter.getValue();

        List<Camera> filtered = all.stream()
                .filter(room -> filter == null || room.getStato() == filter)
                .filter(room -> term.isEmpty() || matches(room, term))
                .toList();

        grid.setItems(filtered);
        String label = filtered.size() == 1 ? "camera" : "camere";
        counter.setText(filtered.size() + " " + label
                + (filtered.size() == all.size() ? " in archivio" : " su " + all.size()));
    }

    private boolean matches(Camera room, String term) {
        String haystack = String.join(" ",
                room.getNumero() == null ? "" : room.getNumero(),
                UiText.roomTypeLabel(room.getTipologia()),
                UiText.roomStatusLabel(room.getStato()),
                room.getNota() == null ? "" : room.getNota()).toLowerCase(Locale.ITALY);
        return haystack.contains(term);
    }

    private void openRoomForm(Camera existing) {
        boolean editing = existing != null;
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(editing ? "Modifica camera " + existing.getNumero() : "Nuova camera");
        dialog.setWidth("min(34rem, 92vw)");

        TextField numero = new TextField("Numero camera");
        numero.setPlaceholder("es. 301");
        numero.setRequiredIndicatorVisible(true);

        IntegerField piano = new IntegerField("Piano");
        piano.setMin(0);
        piano.setValue(editing ? existing.getPiano() : 1);

        ComboBox<TipologiaCamera> tipologia = new ComboBox<>("Tipologia");
        tipologia.setItems(TipologiaCamera.values());
        tipologia.setItemLabelGenerator(UiText::roomTypeLabel);
        tipologia.setRequiredIndicatorVisible(true);

        BigDecimalField prezzoBase = new BigDecimalField("Prezzo base per notte (EUR)");
        prezzoBase.setHelperText("Tariffa di una notte fuori stagione.");
        prezzoBase.setRequiredIndicatorVisible(true);

        IntegerField maxOspiti = new IntegerField("Capienza massima");
        maxOspiti.setMin(1);
        maxOspiti.setValue(editing ? existing.getMaxOspiti() : 2);

        TextArea nota = new TextArea("Nota");
        nota.setPlaceholder("Descrizione o annotazioni interne");

        if (editing) {
            numero.setValue(existing.getNumero());
            tipologia.setValue(existing.getTipologia());
            prezzoBase.setValue(existing.getPrezzoBase());
            nota.setValue(existing.getNota() == null ? "" : existing.getNota());
        } else {
            tipologia.setValue(TipologiaCamera.DOUBLE);
        }

        VerticalLayout form = new VerticalLayout(numero, piano, tipologia, prezzoBase, maxOspiti, nota);
        form.setPadding(false);
        form.setSpacing(true);
        form.setWidthFull();
        dialog.add(form);

        Button cancel = new Button("Annulla", event -> dialog.close());
        Button save = new Button(editing ? "Salva modifiche" : "Crea camera", event -> {
            BigDecimal price = prezzoBase.getValue();
            Integer floor = piano.getValue();
            Integer guests = maxOspiti.getValue();
            if (numero.isEmpty() || tipologia.isEmpty() || price == null || floor == null || guests == null) {
                UiFeedback.warning("Compila tutti i campi obbligatori della camera.");
                return;
            }
            try {
                Sessione session = UiSession.requireCurrent();
                String note = nota.getValue() == null || nota.getValue().isBlank() ? null : nota.getValue().trim();
                if (editing) {
                    rooms.update(session, existing.getId(), numero.getValue(), floor,
                            tipologia.getValue(), price, guests, note);
                    UiFeedback.success("Camera " + existing.getNumero() + " aggiornata.");
                } else {
                    Camera created = rooms.add(session, numero.getValue(), floor,
                            tipologia.getValue(), price, guests, note);
                    UiFeedback.success("Camera " + created.getNumero() + " creata.");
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

    private void openStatusDialog(Camera room) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Stato della camera " + room.getNumero());
        dialog.setWidth("min(32rem, 92vw)");

        ComboBox<StatoCamera> stato = new ComboBox<>("Nuovo stato");
        stato.setItems(StatoCamera.values());
        stato.setItemLabelGenerator(UiText::roomStatusLabel);
        stato.setValue(room.getStato());
        stato.setWidthFull();
        stato.setRequiredIndicatorVisible(true);

        Paragraph hint = new Paragraph(
                "Lo stato Occupata viene impostato solo da check-in e check-out. "
                        + "Lo stato Manutenzione puo' essere impostato solo se la camera non ha prenotazioni attive.");
        hint.getStyle()
                .set("margin", "0")
                .set("font-size", "var(--lumo-font-size-s)")
                .set("color", "var(--lumo-secondary-text-color)");

        VerticalLayout form = new VerticalLayout(stato, hint);
        form.setPadding(false);
        form.setSpacing(true);
        form.setWidthFull();
        dialog.add(form);

        Button cancel = new Button("Annulla", event -> dialog.close());
        Button save = new Button("Aggiorna stato", event -> {
            if (stato.isEmpty()) {
                UiFeedback.warning("Seleziona lo stato da applicare.");
                return;
            }
            try {
                StatoCamera target = stato.getValue();
                rooms.changeStatus(UiSession.requireCurrent(), room.getId(), target);
                UiFeedback.success("Stato della camera " + room.getNumero()
                        + " aggiornato: " + UiText.roomStatusLabel(target) + ".");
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

    private void confirmDelete(Camera room) {
        UiFeedback.confirm("Elimina camera",
                "Vuoi eliminare definitivamente la camera " + room.getNumero() + "?",
                "Elimina", true, () -> {
                    try {
                        rooms.delete(UiSession.requireCurrent(), room.getId());
                        UiFeedback.success("Camera " + room.getNumero() + " eliminata.");
                        refreshGrid();
                    } catch (RuntimeException ex) {
                        UiFeedback.handle(ex);
                    }
                });
    }
}
