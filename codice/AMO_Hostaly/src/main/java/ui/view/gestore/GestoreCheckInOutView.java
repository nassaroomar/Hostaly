package ui.view.gestore;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import enums.Ruolo;
import enums.StatoCamera;
import enums.StatoPrenotazione;
import model.Camera;
import model.Fattura;
import model.Prenotazione;
import service.AuthService;
import service.BookingService;
import service.CheckInOutService;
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
 * Arrivals and departures desk (FR-21 .. FR-23, rules R6 / R7): the check-in
 * of the guests expected today and the check-out that closes the stay and
 * issues the invoice.
 */
@Route(value = "gestore/check-in", layout = MainLayout.class)
@PageTitle("Hostaly | Check-in e check-out")
public class GestoreCheckInOutView extends ProtectedView {

    private final BookingService bookings;
    private final CheckInOutService checkInOut;
    private final RoomService rooms;

    private final Grid<Prenotazione> arrivals = new Grid<>(Prenotazione.class, false);
    private final Grid<Prenotazione> inHouse = new Grid<>(Prenotazione.class, false);
    private final Span arrivalsNote = new Span();
    private final Span inHouseNote = new Span();

    private Map<Long, Camera> roomsById = Map.of();

    public GestoreCheckInOutView(AuthService auth, BookingService bookings,
                                 CheckInOutService checkInOut, RoomService rooms) {
        super(auth);
        this.bookings = bookings;
        this.checkInOut = checkInOut;
        this.rooms = rooms;

        add(new PageHeader("Reception", "Check-in e check-out",
                "Registra l'ingresso degli ospiti attesi e l'uscita di chi lascia la camera: "
                        + "il check-out emette la fattura e mette la camera da pulire."));

        Button reload = new Button("Aggiorna", VaadinIcon.REFRESH.create(), event -> refresh());
        reload.addThemeVariants(ButtonVariant.LUMO_TERTIARY);

        configureArrivals();
        configureInHouse();

        VerticalLayout arrivalsCard = card("Arrivi da registrare", arrivalsNote, arrivals);
        VerticalLayout inHouseCard = card("Ospiti in casa", inHouseNote, inHouse);

        VerticalLayout columns = new VerticalLayout(arrivalsCard, inHouseCard);
        columns.setPadding(false);
        columns.setSpacing(true);
        columns.setWidthFull();

        add(reload, columns);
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

    private VerticalLayout card(String title, Span note, Grid<Prenotazione> grid) {
        H3 heading = new H3(title);
        heading.getStyle().set("margin", "0");

        note.getStyle()
                .set("font-size", "var(--lumo-font-size-s)")
                .set("color", "var(--lumo-secondary-text-color)");

        VerticalLayout box = new VerticalLayout(heading, note, grid);
        box.setPadding(true);
        box.setSpacing(true);
        box.setWidthFull();
        box.getStyle()
                .set("gap", "0.5rem")
                .set("background", "var(--lumo-base-color)")
                .set("border", "1px solid var(--lumo-contrast-10pct)")
                .set("border-radius", "var(--lumo-border-radius-l)")
                .set("box-shadow", "var(--lumo-box-shadow-xs)");
        grid.setWidthFull();
        return box;
    }

    private void configureArrivals() {
        arrivals.addColumn(Prenotazione::getNomeCliente).setHeader("Cliente").setAutoWidth(true);
        arrivals.addColumn(booking -> roomLabel(booking.getIdCamera()))
                .setHeader("Camera").setAutoWidth(true).setFlexGrow(0);
        arrivals.addColumn(booking -> UiFormat.date(booking.getCheckIn()))
                .setHeader("Arrivo").setAutoWidth(true).setFlexGrow(0);
        arrivals.addColumn(booking -> UiFormat.date(booking.getCheckOut()))
                .setHeader("Partenza").setAutoWidth(true).setFlexGrow(0);
        arrivals.addComponentColumn(this::roomStateBadge).setHeader("Stato camera").setAutoWidth(true);
        arrivals.addComponentColumn(this::checkInAction).setHeader("Azione").setAutoWidth(true);
        arrivals.setAllRowsVisible(true);
    }

    private void configureInHouse() {
        inHouse.addColumn(Prenotazione::getNomeCliente).setHeader("Cliente").setAutoWidth(true);
        inHouse.addColumn(booking -> roomLabel(booking.getIdCamera()))
                .setHeader("Camera").setAutoWidth(true).setFlexGrow(0);
        inHouse.addColumn(booking -> UiFormat.date(booking.getCheckIn()))
                .setHeader("Arrivo").setAutoWidth(true).setFlexGrow(0);
        inHouse.addColumn(booking -> UiFormat.date(booking.getCheckOut()))
                .setHeader("Partenza prevista").setAutoWidth(true);
        inHouse.addComponentColumn(this::departureBadge).setHeader("Partenza").setAutoWidth(true);
        inHouse.addComponentColumn(this::checkOutAction).setHeader("Azione").setAutoWidth(true);
        inHouse.setAllRowsVisible(true);
    }

    private String roomLabel(long roomId) {
        Camera room = roomsById.get(roomId);
        return room == null ? "-" : room.getNumero();
    }

    /** The data model has no invoice number yet: the id is used as reference. */
    private static String invoiceLabel(Fattura invoice) {
        return invoice.getNumeroFattura() == null || invoice.getNumeroFattura().isBlank()
                ? "#" + invoice.getId()
                : invoice.getNumeroFattura();
    }

    private StatusBadge roomStateBadge(Prenotazione booking) {
        Camera room = roomsById.get(booking.getIdCamera());
        if (room == null) {
            return new StatusBadge("-", "error");
        }
        StatoCamera stato = room.getStato();
        String theme = stato == StatoCamera.AVAILABLE ? "success"
                : stato == StatoCamera.MAINTENANCE ? "error" : "contrast";
        return new StatusBadge(UiText.roomStatusLabel(stato), theme);
    }

    private StatusBadge departureBadge(Prenotazione booking) {
        LocalDate today = LocalDate.now();
        LocalDate planned = booking.getCheckOut();
        if (planned == null) {
            return new StatusBadge("-", "contrast");
        }
        if (planned.isBefore(today)) {
            return new StatusBadge("In ritardo", "error");
        }
        if (planned.equals(today)) {
            return new StatusBadge("Oggi", "primary");
        }
        return new StatusBadge("Prevista " + UiFormat.date(planned), "contrast");
    }

    private Button checkInAction(Prenotazione booking) {
        Button checkIn = new Button("Check-in", VaadinIcon.ENTER_ARROW.create(), event ->
                UiFeedback.confirm("Registra check-in",
                        "Check-in di " + booking.getNomeCliente() + " nella camera "
                                + roomLabel(booking.getIdCamera()) + "?",
                        "Check-in", false, () -> {
                            try {
                                checkInOut.checkIn(UiSession.requireCurrent(), booking.getId());
                                UiFeedback.success("Check-in registrato: camera "
                                        + roomLabel(booking.getIdCamera()) + " occupata.");
                                refresh();
                            } catch (RuntimeException ex) {
                                UiFeedback.handle(ex);
                            }
                        }));
        checkIn.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL,
                ButtonVariant.LUMO_SUCCESS);
        return checkIn;
    }

    private Button checkOutAction(Prenotazione booking) {
        Button checkOut = new Button("Check-out", VaadinIcon.EXIT.create(), event ->
                UiFeedback.confirm("Registra check-out",
                        "Check-out di " + booking.getNomeCliente() + "? Verra' emessa la fattura finale "
                                + "e la camera passera' a \"Da pulire\".",
                        "Check-out", false, () -> {
                            try {
                                Fattura invoice = checkInOut.checkOut(UiSession.requireCurrent(), booking.getId());
                                UiFeedback.success("Check-out registrato. Fattura "
                                        + invoiceLabel(invoice) + " emessa: "
                                        + UiFormat.money(invoice.getTotale()) + ".");
                                refresh();
                            } catch (RuntimeException ex) {
                                UiFeedback.handle(ex);
                            }
                        }));
        checkOut.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
        return checkOut;
    }

    private void refresh() {
        try {
            Sessione session = UiSession.requireCurrent();
            LocalDate today = LocalDate.now();            List<Prenotazione> all = bookings.findAll(session);
            roomsById = rooms.findAll().stream()
                    .collect(Collectors.toMap(Camera::getId, room -> room, (first, second) -> first));

            List<Prenotazione> expected = all.stream()
                    .filter(booking -> booking.getStato() == StatoPrenotazione.CONFIRMED)
                    .filter(booking -> booking.getCheckIn() != null && !booking.getCheckIn().isAfter(today))
                    .sorted(Comparator.comparing(Prenotazione::getCheckIn))
                    .toList();

            List<Prenotazione> guests = all.stream()
                    .filter(booking -> booking.getStato() == StatoPrenotazione.CHECKED_IN)
                    .sorted(Comparator.comparing(Prenotazione::getCheckOut,
                            Comparator.nullsLast(Comparator.naturalOrder())))
                    .toList();

            arrivals.setItems(expected);
            inHouse.setItems(guests);
            arrivalsNote.setText(expected.isEmpty()
                    ? "Nessun arrivo da registrare."
                    : expected.size() + (expected.size() == 1 ? " arrivo da registrare" : " arrivi da registrare"));
            inHouseNote.setText(guests.isEmpty()
                    ? "Nessun ospite in casa."
                    : guests.size() + (guests.size() == 1 ? " soggiorno in corso" : " soggiorni in corso"));
        } catch (RuntimeException ex) {
            UiFeedback.handle(ex);
        }
    }
}
