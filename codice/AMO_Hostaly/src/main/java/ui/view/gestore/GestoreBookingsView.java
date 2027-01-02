package ui.view.gestore;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent.Alignment;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import enums.Ruolo;
import enums.StatoPrenotazione;
import model.Camera;
import model.Preventivo;
import model.Prenotazione;
import model.Utenti;
import service.AuthService;
import service.BookingService;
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
 * Reception booking desk (FR-13 .. FR-17, FR-19): the list of the requests
 * with confirm / reject / date change, plus the walk-in booking of a guest
 * who shows up at the desk.
 */
@Route(value = "gestore/prenotazioni", layout = MainLayout.class)
@PageTitle("Hostaly | Prenotazioni")
public class GestoreBookingsView extends ProtectedView {

    private final BookingService bookings;
    private final RoomService rooms;

    private final Grid<Prenotazione> grid = new Grid<>(Prenotazione.class, false);
    private final TextField search = new TextField("Cerca");
    private final ComboBox<StatoPrenotazione> stateFilter = new ComboBox<>("Filtra per stato");
    private final Span counter = new Span();

    private Map<Long, String> roomNumbers = Map.of();
    private Map<Long, BigDecimal> stayTotals = Map.of();

    public GestoreBookingsView(AuthService auth, BookingService bookings, RoomService rooms) {
        super(auth);
        this.bookings = bookings;
        this.rooms = rooms;

        add(new PageHeader("Reception", "Prenotazioni",
                "Richieste dei clienti da confermare o rifiutare, prenotazioni attive e "
                        + "registrazione di un ospite arrivato direttamente in reception."));

        search.setPlaceholder("Cliente, camera o numero prenotazione");
        search.setClearButtonVisible(true);
        search.addValueChangeListener(event -> refresh());

        stateFilter.setItems(StatoPrenotazione.values());
        stateFilter.setItemLabelGenerator(UiText::bookingStatusLabel);
        stateFilter.setPlaceholder("Tutti gli stati");
        stateFilter.setClearButtonVisible(true);
        stateFilter.addValueChangeListener(event -> refresh());

        Button walkIn = new Button("Prenotazione in reception", VaadinIcon.PLUS.create(),
                event -> openWalkInDialog());
        walkIn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        counter.getStyle()
                .set("margin-left", "auto")
                .set("font-size", "var(--lumo-font-size-s)")
                .set("color", "var(--lumo-secondary-text-color)");

        HorizontalLayout toolbar = new HorizontalLayout(search, stateFilter, walkIn, counter);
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
        grid.addColumn(Prenotazione::getId).setHeader("#").setAutoWidth(true).setFlexGrow(0);
        grid.addColumn(Prenotazione::getNomeCliente).setHeader("Cliente").setAutoWidth(true);
        grid.addColumn(booking -> roomNumber(booking.getIdCamera()))
                .setHeader("Camera").setAutoWidth(true).setFlexGrow(0);
        grid.addColumn(booking -> UiFormat.date(booking.getCheckIn()))
                .setHeader("Check-in").setAutoWidth(true).setFlexGrow(0);
        grid.addColumn(booking -> UiFormat.date(booking.getCheckOut()))
                .setHeader("Check-out").setAutoWidth(true).setFlexGrow(0);
        grid.addColumn(Prenotazione::getNotti).setHeader("Notti").setAutoWidth(true).setFlexGrow(0);
        grid.addColumn(booking -> {
            BigDecimal total = stayTotals.get(booking.getId());
            return total == null ? "-" : UiFormat.money(total);
        }).setHeader("Totale soggiorno").setAutoWidth(true);
        grid.addComponentColumn(this::stateBadge).setHeader("Stato").setAutoWidth(true);
        grid.addComponentColumn(this::bookingActions).setHeader("Azioni").setAutoWidth(true);
        grid.setAllRowsVisible(true);
    }

    private StatusBadge stateBadge(Prenotazione booking) {
        StatoPrenotazione stato = booking.getStato();
        String theme = switch (stato) {
            case PENDING -> "contrast";
            case CONFIRMED -> "primary";
            case CHECKED_IN -> "success";
            case CHECKED_OUT -> "";
            case CANCELLED, REJECTED -> "error";
        };
        return new StatusBadge(UiText.bookingStatusLabel(stato), theme);
    }

    private HorizontalLayout bookingActions(Prenotazione booking) {
        HorizontalLayout actions = new HorizontalLayout();
        actions.setPadding(false);
        actions.setSpacing(false);
        actions.getStyle().set("gap", "0.25rem");

        if (booking.getStato() == StatoPrenotazione.PENDING) {
            Button confirm = new Button("Conferma", event -> confirmBooking(booking));
            confirm.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL,
                    ButtonVariant.LUMO_SUCCESS);

            Button reject = new Button("Rifiuta", event -> openRejectDialog(booking));
            reject.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL,
                    ButtonVariant.LUMO_ERROR);
            actions.add(confirm, reject);
        }

        if (booking.getStato() == StatoPrenotazione.PENDING
                || booking.getStato() == StatoPrenotazione.CONFIRMED) {
            Button dates = new Button("Date", event -> openDatesDialog(booking));
            dates.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
            actions.add(dates);
        }

        if (actions.getComponentCount() == 0) {
            Span none = new Span("-");
            none.getStyle().set("color", "var(--lumo-secondary-text-color)");
            actions.add(none);
        }
        return actions;
    }

    private String roomNumber(long roomId) {
        return roomNumbers.getOrDefault(roomId, "-");
    }

    private void refresh() {
        try {
            Sessione session = UiSession.requireCurrent();
            List<Prenotazione> all = bookings.findAll(session);
            roomNumbers = rooms.findAll().stream()
                    .collect(Collectors.toMap(Camera::getId, Camera::getNumero, (first, second) -> first));

            Map<Long, BigDecimal> totals = new HashMap<>();
            for (Prenotazione booking : all) {
                totals.put(booking.getId(), stayTotal(booking));
            }
            stayTotals = totals;

            StatoPrenotazione filter = stateFilter.getValue();
            String term = search.getValue() == null ? "" : search.getValue().trim().toLowerCase(Locale.ITALY);

            List<Prenotazione> filtered = all.stream()
                    .filter(booking -> filter == null || booking.getStato() == filter)
                    .filter(booking -> term.isEmpty() || matches(booking, term))
                    .toList();

            grid.setItems(filtered);
            long pending = all.stream().filter(booking -> booking.getStato() == StatoPrenotazione.PENDING).count();
            String label = filtered.size() == 1 ? "prenotazione" : "prenotazioni";
            counter.setText(filtered.size() + " " + label + " (" + pending + " in attesa)");
        } catch (RuntimeException ex) {
            UiFeedback.handle(ex);
        }
    }

    /**
     * Price of the stay. The booking does not store the amount (the data model
     * has no price column), so the quote is recomputed night by night.
     */
    private BigDecimal stayTotal(Prenotazione booking) {
        if (booking.getPrezzoCameraTotale() != null) {
            return booking.getPrezzoCameraTotale();
        }
        try {
            return bookings.quoteForRoom(booking.getIdCamera(), booking.getCheckIn(), booking.getCheckOut())
                    .getTotale();
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private boolean matches(Prenotazione booking, String term) {
        String haystack = String.join(" ",
                String.valueOf(booking.getId()),
                booking.getNomeCliente() == null ? "" : booking.getNomeCliente(),
                roomNumber(booking.getIdCamera()),
                UiText.bookingStatusLabel(booking.getStato())).toLowerCase(Locale.ITALY);
        return haystack.contains(term);
    }

    private void confirmBooking(Prenotazione booking) {
        UiFeedback.confirm("Conferma prenotazione",
                "Confermare la prenotazione #" + booking.getId() + " di " + booking.getNomeCliente()
                        + " per la camera " + roomNumber(booking.getIdCamera()) + "?",
                "Conferma", false, () -> {
                    try {
                        bookings.confirm(UiSession.requireCurrent(), booking.getId());
                        UiFeedback.success("Prenotazione #" + booking.getId() + " confermata.");
                        refresh();
                    } catch (RuntimeException ex) {
                        UiFeedback.handle(ex);
                    }
                });
    }

    private void openRejectDialog(Prenotazione booking) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Rifiuta prenotazione #" + booking.getId());
        dialog.setWidth("min(32rem, 92vw)");

        Paragraph intro = new Paragraph("Il motivo e' obbligatorio e viene registrato sulla prenotazione.");
        intro.getStyle()
                .set("margin", "0")
                .set("font-size", "var(--lumo-font-size-s)")
                .set("color", "var(--lumo-secondary-text-color)");

        TextArea reason = new TextArea("Motivo del rifiuto");
        reason.setRequiredIndicatorVisible(true);
        reason.setWidthFull();
        reason.setPlaceholder("es. camera non disponibile per le date richieste");

        VerticalLayout form = new VerticalLayout(intro, reason);
        form.setPadding(false);
        form.setSpacing(true);
        form.setWidthFull();
        dialog.add(form);

        Button cancel = new Button("Annulla", event -> dialog.close());
        Button save = new Button("Rifiuta prenotazione", event -> {
            if (reason.isEmpty() || reason.getValue().isBlank()) {
                UiFeedback.warning("Scrivi il motivo del rifiuto.");
                return;
            }
            try {
                bookings.reject(UiSession.requireCurrent(), booking.getId(), reason.getValue());
                UiFeedback.success("Prenotazione #" + booking.getId() + " rifiutata.");
                dialog.close();
                refresh();
            } catch (RuntimeException ex) {
                UiFeedback.handle(ex);
            }
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_ERROR);

        dialog.getFooter().add(cancel, save);
        dialog.open();
    }

    private void openDatesDialog(Prenotazione booking) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Modifica date prenotazione #" + booking.getId());
        dialog.setWidth("min(32rem, 92vw)");

        DatePicker checkIn = new DatePicker("Nuovo check-in");
        checkIn.setValue(booking.getCheckIn());
        checkIn.setRequiredIndicatorVisible(true);

        DatePicker checkOut = new DatePicker("Nuovo check-out");
        checkOut.setValue(booking.getCheckOut());
        checkOut.setRequiredIndicatorVisible(true);

        Paragraph hint = new Paragraph("Le date vengono accettate solo se la camera e' libera: "
                + "in caso di conflitto la prenotazione resta com'e'.");
        hint.getStyle()
                .set("margin", "0")
                .set("font-size", "var(--lumo-font-size-s)")
                .set("color", "var(--lumo-secondary-text-color)");

        VerticalLayout form = new VerticalLayout(checkIn, checkOut, hint);
        form.setPadding(false);
        form.setSpacing(true);
        form.setWidthFull();
        dialog.add(form);

        Button cancel = new Button("Annulla", event -> dialog.close());
        Button save = new Button("Salva date", event -> {
            LocalDate from = checkIn.getValue();
            LocalDate to = checkOut.getValue();
            if (from == null || to == null) {
                UiFeedback.warning("Indica la data di check-in e di check-out.");
                return;
            }
            try {
                bookings.changeDates(UiSession.requireCurrent(), booking.getId(), from, to);
                UiFeedback.success("Date della prenotazione #" + booking.getId() + " aggiornate.");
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

    private void openWalkInDialog() {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Prenotazione in reception");
        dialog.setWidth("min(36rem, 94vw)");

        List<Utenti> guests = auth().listClienti();
        ComboBox<Utenti> guest = new ComboBox<>("Cliente");
        guest.setItems(guests);
        guest.setItemLabelGenerator(user -> user.getFullName() + " (" + user.getUsername() + ")");
        guest.setWidthFull();
        guest.setRequiredIndicatorVisible(true);

        DatePicker checkIn = new DatePicker("Check-in");
        checkIn.setValue(LocalDate.now());
        checkIn.setRequiredIndicatorVisible(true);

        DatePicker checkOut = new DatePicker("Check-out");
        checkOut.setValue(LocalDate.now().plusDays(1));
        checkOut.setRequiredIndicatorVisible(true);

        ComboBox<Preventivo> room = new ComboBox<>("Camera disponibile");
        room.setWidthFull();
        room.setRequiredIndicatorVisible(true);
        room.setPlaceholder("Scegli le date per vedere le camere libere");
        room.setItemLabelGenerator(quote -> "Camera " + quote.getNumeroCamera() + " - "
                + quote.getNotti() + " notti - " + UiFormat.money(quote.getTotale()));

        Runnable reloadRooms = () -> {
            LocalDate from = checkIn.getValue();
            LocalDate to = checkOut.getValue();
            if (from == null || to == null || !from.isBefore(to)) {
                room.setItems(List.of());
                return;
            }
            try {
                room.setItems(bookings.availableQuotes(from, to, null));
            } catch (RuntimeException ex) {
                room.setItems(List.of());
                UiFeedback.handle(ex);
            }
        };
        checkIn.addValueChangeListener(event -> reloadRooms.run());
        checkOut.addValueChangeListener(event -> reloadRooms.run());
        reloadRooms.run();

        Paragraph hint = new Paragraph("La prenotazione nasce gia' confermata e la camera viene occupata "
                + "solo con il check-in.");
        hint.getStyle()
                .set("margin", "0")
                .set("font-size", "var(--lumo-font-size-s)")
                .set("color", "var(--lumo-secondary-text-color)");

        VerticalLayout form = new VerticalLayout(guest, checkIn, checkOut, room, hint);
        form.setPadding(false);
        form.setSpacing(true);
        form.setWidthFull();
        dialog.add(form);

        Button cancel = new Button("Annulla", event -> dialog.close());
        Button save = new Button("Registra prenotazione", event -> {
            if (guest.isEmpty() || checkIn.getValue() == null
                    || checkOut.getValue() == null || room.isEmpty()) {
                UiFeedback.warning("Completa cliente, date e camera.");
                return;
            }
            try {
                Prenotazione created = bookings.walkInBooking(UiSession.requireCurrent(),
                        guest.getValue().getId(), room.getValue().getIdCamera(),
                        checkIn.getValue(), checkOut.getValue());
                UiFeedback.success("Prenotazione #" + created.getId() + " registrata per "
                        + created.getNomeCliente() + ".");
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
}
