package service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import dao.BookingDao;
import dao.BookingServiceLineDao;
import dao.InvoiceDao;
import dao.RoomDao;
import dao.ServiceDao;
import dao.UserDao;
import enums.Ruolo;
import enums.StatoCamera;
import enums.StatoPrenotazione;
import enums.TipologiaCamera;
import model.Camera;
import model.Prenotazione;
import model.PrenotazioneObserver;
import model.PrenotazioneServizio;
import model.Preventivo;
import model.ServizioExtra;
import model.Utenti;

/**
 * Booking flow (SRS FR-08, FR-13 .. FR-18, rules R1 .. R4).
 *
 * <ul>
 * <li>R1 — a stay lasts at least one night and never starts in the past;</li>
 * <li>R2 — a room is bookable on [checkIn, checkOut) only when it is free
 *     for the whole period and not under maintenance;</li>
 * <li>R3 — PENDING, CONFIRMED and CHECKED_IN bookings occupy the room,
 *     CANCELLED, REJECTED and CHECKED_OUT ones free it;</li>
 * <li>R4 — client requests are born PENDING, staff walk-ins are born
 *     CONFIRMED.</li>
 * </ul>
 *
 * The stay price is obtained from the {@link MotorePrezzatura} contract
 * through the {@link PrezzaturaAdapter} (Adapter pattern); every change of
 * the booking state is notified to the registered observers
 * ({@link PrenotazioneObserver}, Observer pattern).
 *
 * Note: the quote stored on the booking is an in-memory preview — the data
 * model has no price column because the authoritative total is recomputed
 * night by night by the invoice at check-out (FR-24).
 */
public class BookingService {

    private static final Logger LOGGER = LogManager.getLogger(BookingService.class);

    private final BookingDao bookings = BookingDao.getInstance();

    private final RoomDao rooms = RoomDao.getInstance();

    private final UserDao users = UserDao.getInstance();

    private final ServiceDao services = ServiceDao.getInstance();

    private final BookingServiceLineDao serviceLines = BookingServiceLineDao.getInstance();

    private final InvoiceDao invoices = InvoiceDao.getInstance();

    private final MotorePrezzatura pricing;

    private final AccessControl access;

    private final Clock clock;

    /** Observers attached to every booking handled by this service. */
    private final List<PrenotazioneObserver> observers = new CopyOnWriteArrayList<>();

    public BookingService() {
        this(new PrezzaturaAdapter(new PricingService(), Clock.systemDefaultZone()),
                new AccessControl(), Clock.systemDefaultZone());
    }

    public BookingService(MotorePrezzatura pricing, AccessControl access, Clock clock) {
        if (pricing == null || access == null || clock == null) {
            throw new ValidationException("Motore di prezzatura, controllo accessi o clock non validi");
        }
        this.pricing = pricing;
        this.access = access;
        this.clock = clock;
    }

    // ------------------------------------------------------------------
    // Observers (Observer pattern)
    // ------------------------------------------------------------------

    /**
     * Registers an observer that will be attached to every booking handled
     * by this service (FR-18).
     */
    public void addObserver(PrenotazioneObserver observer) {
        if (observer != null && !observers.contains(observer)) {
            observers.add(observer);
        }
    }

    /** Removes a previously registered observer. */
    public void removeObserver(PrenotazioneObserver observer) {
        observers.remove(observer);
    }

    // ------------------------------------------------------------------
    // Quotes (FR-08, FR-10 .. FR-12)
    // ------------------------------------------------------------------

    /**
     * Analytical quote of a stay on a specific date range for one room:
     * base price, season factor and final rate for every night (FR-12).
     */
    public Preventivo quoteForRoom(long roomId, LocalDate checkIn, LocalDate checkOut) {
        return pricing.quote(requireRoom(roomId), checkIn, checkOut);
    }

    /**
     * Available rooms for the given dates, each with its seasonal quote
     * (FR-08): rooms under maintenance and rooms already engaged by a
     * PENDING / CONFIRMED / CHECKED_IN booking are excluded.
     *
     * @param tipo optional room type filter, null for every type
     */
    public List<Preventivo> availableQuotes(LocalDate checkIn, LocalDate checkOut, TipologiaCamera tipo) {
        if (checkIn == null || checkOut == null || !checkIn.isBefore(checkOut)) {
            throw new ValidationException("Intervallo date non valido: " + checkIn + " -> " + checkOut);
        }
        List<Preventivo> quotes = new ArrayList<>();
        for (Camera room : rooms.findAll()) {
            if (tipo != null && room.getTipologia() != tipo) {
                continue;
            }
            if (!isAvailable(room.getId(), checkIn, checkOut, null)) {
                continue;
            }
            quotes.add(pricing.quote(room, checkIn, checkOut));
        }
        LOGGER.info("event=BOOKING_QUOTE_SEARCH checkIn={} checkOut={} type={} available={}",
                checkIn, checkOut, tipo, quotes.size());
        return quotes;
    }

    // ------------------------------------------------------------------
    // Availability (FR-14, rules R2 / R3)
    // ------------------------------------------------------------------

    /**
     * True when the room can host the stay [checkIn, checkOut): it exists,
     * it is not under maintenance and no PENDING / CONFIRMED / CHECKED_IN
     * booking overlaps the interval (R2, R3).
     *
     * @param excludedBookingId booking to ignore while checking, used when
     *                           re-verifying availability of an existing
     *                           booking (FR-17); null to check every booking
     */
    public boolean isAvailable(long roomId, LocalDate checkIn, LocalDate checkOut, Long excludedBookingId) {
        if (checkIn == null || checkOut == null || !checkIn.isBefore(checkOut)) {
            return false;
        }
        Optional<Camera> room = rooms.findById(roomId);
        if (room.isEmpty() || room.get().getStato() == StatoCamera.MAINTENANCE) {
            return false;
        }
        return findConflict(roomId, checkIn, checkOut, excludedBookingId) == null;
    }

    /** True when the room can host the stay, considering every booking. */
    public boolean isAvailable(long roomId, LocalDate checkIn, LocalDate checkOut) {
        return isAvailable(roomId, checkIn, checkOut, null);
    }

    // ------------------------------------------------------------------
    // Booking creation (FR-13, FR-15, rules R1 / R4)
    // ------------------------------------------------------------------

    /**
     * Client request (FR-13): the booking is born PENDING and keeps the
     * seasonal quote of the stay; the room must be free (FR-14).
     */
    public Prenotazione requestBooking(Sessione session, long roomId, LocalDate checkIn, LocalDate checkOut) {
        Utenti actor = access.requireRole(session, Ruolo.CLIENTE);
        long guestId = requireUserId(actor);
        validaDates(checkIn, checkOut);
        Camera room = requireRoom(roomId);
        requireAvailable(room, checkIn, checkOut, null);

        Prenotazione booking = new Prenotazione(guestId, actor.getFullName(), roomId, checkIn, checkOut,
                StatoPrenotazione.PENDING, LocalDateTime.now(clock), null);
        booking.setPrezzoCameraTotale(pricing.quote(room, checkIn, checkOut).getTotale());
        bookings.insert(booking);
        attachObservers(booking);
        booking.notificaOsservatori();

        LOGGER.info("event=BOOKING_REQUESTED bookingId={} roomId={} guest={} checkIn={} checkOut={} price={} user={}",
                booking.getId(), roomId, booking.getNomeCliente(), checkIn, checkOut,
                booking.getPrezzoCameraTotale(), actor.getUsername());
        return booking;
    }

    /**
     * Walk-in booking of the reception desk (FR-15): the staff registers an
     * existing guest and the booking is born CONFIRMED (R4), ready for the
     * check-in.
     */
    public Prenotazione walkInBooking(Sessione session, long guestId, long roomId,
                                      LocalDate checkIn, LocalDate checkOut) {
        Utenti staff = access.requireRole(session, Ruolo.GESTORE, Ruolo.ADMIN);
        Utenti guest = requireGuest(guestId);
        validaDates(checkIn, checkOut);
        Camera room = requireRoom(roomId);
        requireAvailable(room, checkIn, checkOut, null);

        Prenotazione booking = new Prenotazione(guest.getId(), guest.getFullName(), roomId, checkIn, checkOut,
                StatoPrenotazione.CONFIRMED, LocalDateTime.now(clock), null);
        booking.setDataConferma(LocalDateTime.now(clock));
        booking.setPrezzoCameraTotale(pricing.quote(room, checkIn, checkOut).getTotale());
        bookings.insert(booking);
        attachObservers(booking);
        booking.notificaOsservatori();

        LOGGER.info("event=BOOKING_WALK_IN bookingId={} roomId={} guest={} checkIn={} checkOut={} price={} staff={}",
                booking.getId(), roomId, booking.getNomeCliente(), checkIn, checkOut,
                booking.getPrezzoCameraTotale(), staff.getUsername());
        return booking;
    }

    // ------------------------------------------------------------------
    // Decision on a request (FR-16, rule R4)
    // ------------------------------------------------------------------

    /** Confirms a PENDING request: PENDING -> CONFIRMED (FR-16). */
    public Prenotazione confirm(Sessione session, long bookingId) {
        Utenti staff = access.requireRole(session, Ruolo.GESTORE, Ruolo.ADMIN);
        Prenotazione booking = requireBooking(bookingId);
        requireState(booking, StatoPrenotazione.PENDING, "Conferma");

        booking.setDataConferma(LocalDateTime.now(clock));
        booking.setStato(StatoPrenotazione.CONFIRMED);
        bookings.update(booking);

        LOGGER.info("event=BOOKING_CONFIRMED bookingId={} roomId={} guest={} staff={}",
                booking.getId(), booking.getIdCamera(), booking.getNomeCliente(), staff.getUsername());
        return booking;
    }

    /**
     * Rejects a PENDING request with a mandatory reason: PENDING -> REJECTED
     * (FR-16). The reason is stored in the {@code note} column with the
     * {@code "respinta: "} prefix, while the operator and the timestamp
     * reuse the {@code cancelled_by} / {@code cancelled_at} columns.
     */
    public Prenotazione reject(Sessione session, long bookingId, String reason) {
        Utenti staff = access.requireRole(session, Ruolo.GESTORE, Ruolo.ADMIN);
        if (reason == null || reason.isBlank()) {
            throw new ValidationException("Il motivo del rifiuto e' obbligatorio");
        }
        Prenotazione booking = requireBooking(bookingId);
        requireState(booking, StatoPrenotazione.PENDING, "Rifiuto");

        String trimmed = reason.trim();
        booking.setMotivoRifiuto(trimmed);
        booking.setNota(appendReason(booking.getNota(), trimmed));
        booking.setAnnullataDa(staff.getUsername());
        booking.setDataAnnullamento(LocalDateTime.now(clock));
        booking.setStato(StatoPrenotazione.REJECTED);
        bookings.update(booking);

        LOGGER.info("event=BOOKING_REJECTED bookingId={} roomId={} guest={} staff={} reason={}",
                booking.getId(), booking.getIdCamera(), booking.getNomeCliente(), staff.getUsername(), trimmed);
        return booking;
    }

    // ------------------------------------------------------------------
    // Date change (FR-17)
    // ------------------------------------------------------------------

    /**
     * Changes the dates of an active booking (PENDING or CONFIRMED) after
     * re-checking the availability of the room on the new interval and
     * re-pricing the stay (FR-17). On conflict nothing is modified: the
     * booking keeps its original dates and state.
     */
    public Prenotazione changeDates(Sessione session, long bookingId, LocalDate newCheckIn, LocalDate newCheckOut) {
        Utenti actor = access.requireAuthenticated(session);
        Prenotazione booking = requireBooking(bookingId);
        requireOwnerOrStaff(actor, booking);
        if (booking.getStato() != StatoPrenotazione.PENDING
                && booking.getStato() != StatoPrenotazione.CONFIRMED) {
            throw new ConflictException("Modifica date possibile solo su prenotazioni PENDING o CONFIRMED"
                    + " (stato attuale: " + booking.getStato() + ")");
        }
        validaDates(newCheckIn, newCheckOut);
        Camera room = requireRoom(booking.getIdCamera());
        requireAvailable(room, newCheckIn, newCheckOut, booking.getId());

        LocalDate oldCheckIn = booking.getCheckIn();
        LocalDate oldCheckOut = booking.getCheckOut();
        booking.aggiornaDate(newCheckIn, newCheckOut);
        booking.setPrezzoCameraTotale(pricing.quote(room, newCheckIn, newCheckOut).getTotale());
        bookings.update(booking);

        LOGGER.info("event=BOOKING_DATES_CHANGED bookingId={} roomId={} oldIn={} oldOut={} newIn={} newOut={} price={} user={}",
                booking.getId(), booking.getIdCamera(), oldCheckIn, oldCheckOut, newCheckIn, newCheckOut,
                booking.getPrezzoCameraTotale(), actor.getUsername());
        return booking;
    }

    // ------------------------------------------------------------------
    // Extra services (FR-27, rule R8)
    // ------------------------------------------------------------------

    /**
     * Adds an extra service to an active booking (CONFIRMED or CHECKED_IN),
     * freezing the current catalogue price as unit price snapshot (FR-27,
     * R8). Allowed to the owner of the booking or to the staff.
     *
     * @param serviceDate date of use, inside [checkIn, checkOut]; today when
     *                    null
     */
    public PrenotazioneServizio addExtraService(Sessione session, long bookingId, long serviceId,
                                               int quantity, LocalDate serviceDate) {
        Utenti actor = access.requireAuthenticated(session);
        Prenotazione booking = requireBooking(bookingId);
        requireOwnerOrStaff(actor, booking);
        requireActiveBooking(booking, "aggiungere");
        if (quantity < 1) {
            throw new ValidationException("La quantita' deve essere almeno 1");
        }
        ServizioExtra service = services.findById(serviceId)
                .orElseThrow(() -> new ValidationException("Servizio inesistente con id=" + serviceId));
        if (!service.isAttivo()) {
            throw new ConflictException("Il servizio " + service.getNome() + " non e' attualmente disponibile");
        }
        LocalDate date = serviceDate != null ? serviceDate : LocalDate.now(clock);
        if (date.isBefore(booking.getCheckIn()) || date.isAfter(booking.getCheckOut())) {
            throw new ValidationException("La data del servizio deve rientrare nel soggiorno "
                    + booking.getCheckIn() + " -> " + booking.getCheckOut());
        }

        PrenotazioneServizio line = new PrenotazioneServizio();
        line.setIdPrenotazione(booking.getId());
        line.setIdServizio(service.getId());
        line.setNomeServizio(service.getNome());
        line.setCategoria(service.getCategoria());
        line.setPrezzoUnitarioSnapshot(service.getPrezzo());
        line.setQuantita(quantity);
        line.setDataServizio(date);
        line.setAggiuntoDa(actor.getUsername());
        serviceLines.insert(line);

        LOGGER.info("event=EXTRA_SERVICE_ADDED bookingId={} serviceId={} service={} qty={} price={} date={} user={}",
                bookingId, serviceId, service.getNome(), quantity, service.getPrezzo(), date, actor.getUsername());
        return line;
    }

    /**
     * Removes a service line from a booking (FR-27, R8). Allowed only while
     * the booking is active and before the invoice is issued.
     */
    public boolean removeExtraService(Sessione session, long bookingId, long lineId) {
        Utenti actor = access.requireAuthenticated(session);
        Prenotazione booking = requireBooking(bookingId);
        requireOwnerOrStaff(actor, booking);
        requireActiveBooking(booking, "rimuovere");
        if (invoices.findByBookingId(bookingId).isPresent()) {
            throw new ConflictException("Impossibile rimuovere servizi: fattura gia' emessa");
        }
        PrenotazioneServizio line = serviceLines.findById(lineId)
                .orElseThrow(() -> new ValidationException("Riga servizio inesistente con id=" + lineId));
        if (line.getIdPrenotazione() != bookingId) {
            throw new ValidationException("La riga servizio " + lineId
                    + " non appartiene alla prenotazione " + bookingId);
        }
        boolean removed = serviceLines.delete(lineId);
        if (removed) {
            LOGGER.info("event=EXTRA_SERVICE_REMOVED bookingId={} lineId={} serviceId={} user={}",
                    bookingId, lineId, line.getIdServizio(), actor.getUsername());
        }
        return removed;
    }

    /** Service lines of a booking, visible to the owner or to the staff. */
    public List<PrenotazioneServizio> findServiceLines(Sessione session, long bookingId) {
        Utenti actor = access.requireAuthenticated(session);
        Prenotazione booking = requireBooking(bookingId);
        requireOwnerOrStaff(actor, booking);
        return serviceLines.findByBookingId(bookingId);
    }

    // ------------------------------------------------------------------
    // Staff queries (reception screens, FR-21 .. FR-25)
    // ------------------------------------------------------------------

    /**
     * Every booking, most recent stay first: reception staff only. The
     * reception screens filter the list by state and by date.
     */
    public List<Prenotazione> findAll(Sessione session) {
        access.requireRole(session, Ruolo.GESTORE, Ruolo.ADMIN);
        List<Prenotazione> all = new ArrayList<>(bookings.findAll());
        Comparator<Prenotazione> byCheckIn = Comparator.comparing(Prenotazione::getCheckIn,
                Comparator.nullsLast(Comparator.reverseOrder()));
        all.sort(byCheckIn.thenComparing(Comparator.comparingLong(Prenotazione::getId).reversed()));
        return all;
    }

    // ------------------------------------------------------------------
    // Internals
    // ------------------------------------------------------------------

    /** R1: at least one night and no check-in in the past. */
    private void validaDates(LocalDate checkIn, LocalDate checkOut) {
        if (checkIn == null || checkOut == null) {
            throw new ValidationException("Le date di check-in e check-out sono obbligatorie");
        }
        if (!checkIn.isBefore(checkOut)) {
            throw new ValidationException("Il soggiorno deve durare almeno 1 notte (check-out dopo check-in): "
                    + checkIn + " -> " + checkOut);
        }
        LocalDate today = LocalDate.now(clock);
        if (checkIn.isBefore(today)) {
            throw new ValidationException("Data di check-in nel passato: " + checkIn);
        }
    }

    /** R2 / R3: throws when the room cannot host the stay. */
    private void requireAvailable(Camera room, LocalDate checkIn, LocalDate checkOut, Long excludedBookingId) {
        if (room.getStato() == StatoCamera.MAINTENANCE) {
            throw new ConflictException("Camera " + room.getNumero()
                    + " in manutenzione: non disponibile per il soggiorno");
        }
        Prenotazione conflict = findConflict(room.getId(), checkIn, checkOut, excludedBookingId);
        if (conflict != null) {
            throw new ConflictException("Camera " + room.getNumero() + " non disponibile dal "
                    + checkIn + " al " + checkOut + ": prenotazione #" + conflict.getId()
                    + " in stato " + conflict.getStato());
        }
    }

    /**
     * Booking of the room that blocks the interval, or null when the room is
     * free. Only PENDING / CONFIRMED / CHECKED_IN occupy the period (R3).
     */
    private Prenotazione findConflict(long roomId, LocalDate checkIn, LocalDate checkOut, Long excludedBookingId) {
        for (Prenotazione booking : bookings.findAll()) {
            if (booking.getIdCamera() != roomId) {
                continue;
            }
            if (excludedBookingId != null && booking.getId() == excludedBookingId) {
                continue;
            }
            if (!occupiesAvailability(booking.getStato())) {
                continue;
            }
            if (booking.verificaSovrapposizione(checkIn, checkOut)) {
                return booking;
            }
        }
        return null;
    }

    /** States that keep the room busy (R3). */
    private static boolean occupiesAvailability(StatoPrenotazione stato) {
        return stato == StatoPrenotazione.PENDING
                || stato == StatoPrenotazione.CONFIRMED
                || stato == StatoPrenotazione.CHECKED_IN;
    }

    private void requireState(Prenotazione booking, StatoPrenotazione expected, String operation) {
        if (booking.getStato() != expected) {
            throw new ConflictException(operation + " possibile solo su prenotazioni " + expected
                    + " (stato attuale: " + booking.getStato() + ")");
        }
    }

    /** R8: extra services can be managed only on active bookings. */
    private static void requireActiveBooking(Prenotazione booking, String operation) {
        if (booking.getStato() != StatoPrenotazione.CONFIRMED
                && booking.getStato() != StatoPrenotazione.CHECKED_IN) {
            throw new ConflictException("Impossibile " + operation + " servizi: servono prenotazioni"
                    + " CONFIRMED o CHECKED_IN (stato attuale: " + booking.getStato() + ")");
        }
    }

    /** Owner of the booking or reception staff. */
    private void requireOwnerOrStaff(Utenti actor, Prenotazione booking) {
        boolean staff = actor.getRole() == Ruolo.GESTORE || actor.getRole() == Ruolo.ADMIN;
        boolean owner = actor.getRole() == Ruolo.CLIENTE
                && actor.getId() != null && actor.getId() == booking.getIdCliente();
        if (!staff && !owner) {
            throw new AuthorizationException(
                    "Consentito solo al proprietario della prenotazione o allo staff");
        }
    }

    /** Booking loaded from the database with the observers attached. */
    private Prenotazione requireBooking(long bookingId) {
        Prenotazione booking = bookings.findById(bookingId)
                .orElseThrow(() -> new ValidationException("Prenotazione inesistente con id=" + bookingId));
        attachObservers(booking);
        return booking;
    }

    private void attachObservers(Prenotazione booking) {
        for (PrenotazioneObserver observer : observers) {
            booking.aggiungiOsservatore(observer);
        }
    }

    private Camera requireRoom(long roomId) {
        return rooms.findById(roomId)
                .orElseThrow(() -> new ValidationException("Camera inesistente con id=" + roomId));
    }

    private Utenti requireGuest(long guestId) {
        return users.findById(guestId)
                .orElseThrow(() -> new ValidationException("Cliente inesistente con id=" + guestId));
    }

    private static long requireUserId(Utenti user) {
        if (user.getId() == null) {
            throw new ValidationException("Utente senza identificativo: effettuare nuovamente il login");
        }
        return user.getId();
    }

    /** FR-16: reason stored in the note column with the "respinta: " prefix. */
    private static String appendReason(String note, String reason) {
        String formatted = "respinta: " + reason;
        if (note == null || note.isBlank()) {
            return formatted;
        }
        return note + "; " + formatted;
    }
}
