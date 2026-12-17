package service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import dao.BookingDao;
import dao.RoomDao;
import enums.Ruolo;
import enums.StatoCamera;
import enums.StatoPrenotazione;
import enums.TipologiaCamera;
import model.Camera;
import model.Prenotazione;
import model.Utenti;

/**
 * Room registry, operational states and availability (SRS FR-06, FR-07,
 * FR-09, FR-10, rules R2 / R6 / R7).
 *
 * <ul>
 * <li>FR-06: only the ADMIN creates, updates and deletes rooms; a room with
 *     bookings cannot be deleted;</li>
 * <li>FR-07: MANUTENZIONE is set and removed by the ADMIN only, while
 *     OCCUPATA is changed exclusively by check-in / check-out;</li>
 * <li>FR-09: the GESTORE moves the housekeeping state between DA_PULIRE and
 *     DISPONIBILE;</li>
 * <li>FR-10: only the ADMIN changes the base price of a room;</li>
 * <li>R2: a room in MANUTENZIONE is never bookable.</li>
 * </ul>
 */
public class RoomService {

    private static final Logger LOGGER = LogManager.getLogger(RoomService.class);

    private final RoomDao rooms = RoomDao.getInstance();

    private final BookingDao bookings = BookingDao.getInstance();

    private final AccessControl access;

    private final Clock clock;

    public RoomService() {
        this(new AccessControl(), Clock.systemDefaultZone());
    }

    public RoomService(AccessControl access, Clock clock) {
        if (access == null || clock == null) {
            throw new ValidationException("Controllo accessi o clock non validi");
        }
        this.access = access;
        this.clock = clock;
    }

    // ------------------------------------------------------------------
    // Consultation
    // ------------------------------------------------------------------

    public List<Camera> findAll() {
        return rooms.findAll();
    }

    /** Room by id, or a validation error when it does not exist. */
    public Camera get(long roomId) {
        return rooms.findById(roomId)
                .orElseThrow(() -> new ValidationException("Camera inesistente con id=" + roomId));
    }

    /** Room by number, or null when it does not exist. */
    public Camera findByNumber(String number) {
        if (number == null || number.isBlank()) {
            return null;
        }
        return rooms.findByNumber(number.trim()).orElse(null);
    }

    // ------------------------------------------------------------------
    // Registry CRUD (FR-06)
    // ------------------------------------------------------------------

    /**
     * Creates a room (FR-06): ADMIN only, unique number, positive price and
     * capacity. New rooms are born DISPONIBILE.
     */
    public Camera add(Sessione session, String numero, int piano, TipologiaCamera tipologia,
                      BigDecimal prezzoBase, int maxOspiti, String nota) {
        Utenti actor = access.requireAdmin(session);
        validate(numero, piano, tipologia, prezzoBase, maxOspiti);
        String trimmed = numero.trim();
        if (rooms.findByNumber(trimmed).isPresent()) {
            throw new ConflictException("Esiste gia' una camera con il numero " + trimmed);
        }
        Camera room = new Camera(trimmed, piano, tipologia, prezzoBase, maxOspiti, StatoCamera.AVAILABLE, nota);
        rooms.insert(room);
        LOGGER.info("event=ROOM_ADDED roomId={} number={} type={} price={} user={}",
                room.getId(), room.getNumero(), room.getTipologia(), room.getPrezzoBase(), actor.getUsername());
        return room;
    }

    /**
     * Updates the registry data of a room (FR-06): ADMIN only. The
     * operational state is not touched by this operation.
     */
    public Camera update(Sessione session, long roomId, String numero, int piano, TipologiaCamera tipologia,
                         BigDecimal prezzoBase, int maxOspiti, String nota) {
        Utenti actor = access.requireAdmin(session);
        validate(numero, piano, tipologia, prezzoBase, maxOspiti);
        Camera room = get(roomId);
        String trimmed = numero.trim();
        Optional<Camera> sameNumber = rooms.findByNumber(trimmed);
        if (sameNumber.isPresent() && sameNumber.get().getId() != roomId) {
            throw new ConflictException("Esiste gia' una camera con il numero " + trimmed);
        }
        room.setNumero(trimmed);
        room.setPiano(piano);
        room.setTipologia(tipologia);
        room.setPrezzoBase(prezzoBase);
        room.setMaxOspiti(maxOspiti);
        room.setNota(nota);
        rooms.update(room);
        LOGGER.info("event=ROOM_UPDATED roomId={} number={} type={} price={} user={}",
                roomId, trimmed, tipologia, prezzoBase, actor.getUsername());
        return room;
    }

    /** Changes the base price per night (FR-10): ADMIN only. */
    public Camera setBasePrice(Sessione session, long roomId, BigDecimal prezzoBase) {
        Utenti actor = access.requireAdmin(session);
        if (prezzoBase == null || prezzoBase.signum() <= 0) {
            throw new ValidationException("Il prezzo base deve essere maggiore di zero");
        }
        Camera room = get(roomId);
        BigDecimal previous = room.getPrezzoBase();
        room.setPrezzoBase(prezzoBase);
        rooms.update(room);
        LOGGER.info("event=ROOM_PRICE_CHANGED roomId={} old={} new={} user={}",
                roomId, previous, prezzoBase, actor.getUsername());
        return room;
    }

    /**
     * Deletes a room (FR-06): ADMIN only. Blocked when the room is occupied
     * or has bookings registered, so the invoice history stays consistent.
     */
    public void delete(Sessione session, long roomId) {
        Utenti actor = access.requireAdmin(session);
        Camera room = get(roomId);
        if (room.getStato() == StatoCamera.OCCUPIED) {
            throw new ConflictException("Non si puo' eliminare una camera occupata");
        }
        if (!bookings.findByRoomId(roomId).isEmpty()) {
            throw new ConflictException("La camera " + room.getNumero()
                    + " ha prenotazioni registrate: chiuderla invece di eliminarla");
        }
        rooms.delete(roomId);
        LOGGER.info("event=ROOM_DELETED roomId={} number={} user={}",
                roomId, room.getNumero(), actor.getUsername());
    }

    // ------------------------------------------------------------------
    // Operational states (FR-07, FR-09, R2 / R6 / R7)
    // ------------------------------------------------------------------

    /**
     * Manual state change with the transition rules of FR-07 / FR-09:
     * <ul>
     * <li>OCCUPATA can never be set or left manually (check-in / check-out
     *     only);</li>
     * <li>MANUTENZIONE can be set or removed by the ADMIN only, and cannot be
     *     set while the room has active bookings;</li>
     * <li>the GESTORE can only move the housekeeping state between
     *     DA_PULIRE and DISPONIBILE.</li>
     * </ul>
     */
    public Camera changeStatus(Sessione session, long roomId, StatoCamera target) {
        Utenti actor = access.requireAuthenticated(session);
        if (target == null) {
            throw new ValidationException("Stato camera non valido");
        }
        Camera room = get(roomId);
        StatoCamera current = room.getStato();
        if (current == target) {
            return room;
        }
        if (target == StatoCamera.OCCUPIED) {
            throw new ConflictException("Lo stato OCCUPATA viene impostato solo dal check-in");
        }
        if (current == StatoCamera.OCCUPIED) {
            throw new ConflictException("La camera " + room.getNumero()
                    + " e' occupata: effettua prima il check-out della prenotazione");
        }

        boolean admin = actor.getRole() == Ruolo.ADMIN;
        if (target == StatoCamera.MAINTENANCE) {
            access.requireAdmin(session);
            if (hasActiveBooking(roomId)) {
                throw new ConflictException("La camera " + room.getNumero()
                        + " ha prenotazioni attive: impossibile chiuderla per manutenzione");
            }
        } else if (current == StatoCamera.MAINTENANCE) {
            access.requireAdmin(session);
        } else if (!admin) {
            access.requireRole(session, Ruolo.GESTORE);
            boolean housekeeping = (current == StatoCamera.TO_CLEAN && target == StatoCamera.AVAILABLE)
                    || (current == StatoCamera.AVAILABLE && target == StatoCamera.TO_CLEAN);
            if (!housekeeping) {
                throw new AuthorizationException(
                        "Il Gestore puo' solo gestire lo stato di pulizia della camera");
            }
        }

        room.setStato(target);
        rooms.update(room);
        LOGGER.info("event=ROOM_STATUS_CHANGED roomId={} from={} to={} user={}",
                roomId, current, target, actor.getUsername());
        return room;
    }

    /** Closes the room for maintenance (FR-07): ADMIN only. */
    public Camera closeForMaintenance(Sessione session, long roomId) {
        return changeStatus(session, roomId, StatoCamera.MAINTENANCE);
    }

    /** Reopens a room closed for maintenance (FR-07): ADMIN only. */
    public Camera reopen(Sessione session, long roomId) {
        Camera room = get(roomId);
        if (room.getStato() != StatoCamera.MAINTENANCE) {
            throw new ConflictException("La camera " + room.getNumero() + " non e' in manutenzione");
        }
        return changeStatus(session, roomId, StatoCamera.AVAILABLE);
    }

    /** Marks the room as cleaned (FR-09): DA_PULIRE -> DISPONIBILE. */
    public Camera markCleaned(Sessione session, long roomId) {
        return changeStatus(session, roomId, StatoCamera.AVAILABLE);
    }

    /** Marks the room as to clean (FR-09): DISPONIBILE -> DA_PULIRE. */
    public Camera markToClean(Sessione session, long roomId) {
        return changeStatus(session, roomId, StatoCamera.TO_CLEAN);
    }

    /**
     * Re-aligns the operational state with the bookings: a room with a
     * CHECKED_IN booking becomes OCCUPATA, otherwise an available room stays
     * DISPONIBILE. MANUTENZIONE, DA_PULIRE and OCCUPATA are never touched.
     */
    public void synchronizeStatus(long roomId) {
        Optional<Camera> found = rooms.findById(roomId);
        if (found.isEmpty()) {
            return;
        }
        Camera room = found.get();
        StatoCamera current = room.getStato();
        if (current == StatoCamera.MAINTENANCE || current == StatoCamera.TO_CLEAN
                || current == StatoCamera.OCCUPIED) {
            return;
        }
        boolean guestInHouse = bookings.findByRoomId(roomId).stream()
                .anyMatch(booking -> booking.getStato() == StatoPrenotazione.CHECKED_IN);
        StatoCamera target = guestInHouse ? StatoCamera.OCCUPIED : StatoCamera.AVAILABLE;
        if (target != current) {
            room.setStato(target);
            rooms.update(room);
            LOGGER.info("event=ROOM_STATUS_SYNCHRONIZED roomId={} from={} to={}", roomId, current, target);
        }
    }

    // ------------------------------------------------------------------
    // Availability (FR-08, rules R2 / R3)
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
        validateRange(checkIn, checkOut);
        Camera room = get(roomId);
        if (room.getStato() == StatoCamera.MAINTENANCE) {
            return false;
        }
        return findConflict(roomId, checkIn, checkOut, excludedBookingId) == null;
    }

    /** True when the room can host the stay, considering every booking. */
    public boolean isAvailable(long roomId, LocalDate checkIn, LocalDate checkOut) {
        return isAvailable(roomId, checkIn, checkOut, null);
    }

    /** Available rooms for the given dates and optional type (FR-08). */
    public List<Camera> findAvailable(TipologiaCamera tipo, LocalDate checkIn, LocalDate checkOut) {
        validateRange(checkIn, checkOut);
        List<Camera> available = new ArrayList<>();
        for (Camera room : rooms.findAll()) {
            if (tipo != null && room.getTipologia() != tipo) {
                continue;
            }
            if (room.getStato() == StatoCamera.MAINTENANCE) {
                continue;
            }
            if (findConflict(room.getId(), checkIn, checkOut, null) == null) {
                available.add(room);
            }
        }
        return available;
    }

    /** Reason why the room is not available (for the UI), null when it is. */
    public String unavailabilityReason(Camera room, LocalDate checkIn, LocalDate checkOut) {
        if (room == null) {
            return "Camera inesistente";
        }
        if (room.getStato() == StatoCamera.MAINTENANCE) {
            return "In manutenzione";
        }
        if (findConflict(room.getId(), checkIn, checkOut, null) != null) {
            return "Gia' prenotata nel periodo selezionato";
        }
        return null;
    }

    /** Validates a stay interval: both dates and at least one night. */
    public void validateRange(LocalDate checkIn, LocalDate checkOut) {
        if (checkIn == null || checkOut == null) {
            throw new ValidationException("Date di soggiorno obbligatorie");
        }
        if (!checkOut.isAfter(checkIn)) {
            throw new ValidationException("La data di check-out deve essere successiva al check-in");
        }
    }

    /** Local date of the injected clock. */
    public LocalDate today() {
        return LocalDate.now(clock);
    }

    // ------------------------------------------------------------------
    // Internals
    // ------------------------------------------------------------------

    /** Booking of the room that blocks the interval, or null when free. */
    private Prenotazione findConflict(long roomId, LocalDate checkIn, LocalDate checkOut, Long excludedBookingId) {
        for (Prenotazione booking : bookings.findByRoomId(roomId)) {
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

    /** Any booking still holding the room (also PENDING). */
    private boolean hasActiveBooking(long roomId) {
        return bookings.findByRoomId(roomId).stream()
                .anyMatch(booking -> occupiesAvailability(booking.getStato()));
    }

    /** States that keep the room busy (R3). */
    private static boolean occupiesAvailability(StatoPrenotazione stato) {
        return stato == StatoPrenotazione.PENDING
                || stato == StatoPrenotazione.CONFIRMED
                || stato == StatoPrenotazione.CHECKED_IN;
    }

    private void validate(String numero, int piano, TipologiaCamera tipologia,
                          BigDecimal prezzoBase, int maxOspiti) {
        if (numero == null || numero.isBlank()) {
            throw new ValidationException("Il numero della camera e' obbligatorio");
        }
        if (piano < 0) {
            throw new ValidationException("Piano non valido: " + piano);
        }
        if (tipologia == null) {
            throw new ValidationException("La tipologia della camera e' obbligatoria");
        }
        if (prezzoBase == null || prezzoBase.signum() <= 0) {
            throw new ValidationException("Il prezzo base deve essere maggiore di zero");
        }
        if (maxOspiti < 1) {
            throw new ValidationException("La capienza massima deve essere almeno 1");
        }
    }
}
