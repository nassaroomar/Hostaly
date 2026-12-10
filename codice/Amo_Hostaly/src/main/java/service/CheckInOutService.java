package service;

import java.time.Clock;
import java.time.LocalDate;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import dao.BookingDao;
import dao.RoomDao;
import enums.Ruolo;
import enums.StatoCamera;
import enums.StatoPrenotazione;
import model.Camera;
import model.Fattura;
import model.Prenotazione;
import model.Utenti;

/**
 * Check-in / check-out flow (SRS FR-21 .. FR-23, rules R6 / R7).
 *
 * R6: check-in allowed only from the booking check-in date and only when
 *     the room is AVAILABLE (never TO_CLEAN or MAINTENANCE);
 * R7: check-out issues the final invoice automatically and marks the room
 *     TO_CLEAN.
 *
 * Both operations belong to the reception staff (GESTORE / ADMIN).
 */
public class CheckInOutService {

    private static final Logger LOGGER = LogManager.getLogger(CheckInOutService.class);

    private final BookingDao bookings = BookingDao.getInstance();
    private final RoomDao rooms = RoomDao.getInstance();
    private final InvoiceService invoices;
    private final AccessControl access;
    private final Clock clock;

    public CheckInOutService() {
        this(new InvoiceService(), new AccessControl(), Clock.systemDefaultZone());
    }

    public CheckInOutService(InvoiceService invoices, AccessControl access, Clock clock) {
        this.invoices = invoices;
        this.access = access;
        this.clock = clock;
    }

    /**
     * Check-in of a CONFIRMED booking (FR-21 / FR-22): the booking becomes
     * CHECKED_IN and the room OCCUPIED.
     */
    public Prenotazione checkIn(Sessione session, long bookingId) {
        Utenti actor = access.requireRole(session, Ruolo.GESTORE, Ruolo.ADMIN);
        Prenotazione booking = requireBooking(bookingId);
        if (booking.getStato() == StatoPrenotazione.PENDING) {
            throw new ConflictException(
                    "Prenotazione in attesa di conferma: il check-in non e' consentito");
        }
        if (booking.getStato() != StatoPrenotazione.CONFIRMED) {
            throw new ConflictException("Check-in non possibile con stato " + booking.getStato());
        }
        LocalDate today = LocalDate.now(clock);
        if (today.isBefore(booking.getCheckIn())) {
            throw new ConflictException("Check-in anticipato non consentito: la prenotazione vale dal "
                    + booking.getCheckIn());
        }
        if (!today.isBefore(booking.getCheckOut())) {
            throw new ConflictException("Soggiorno scaduto (check-out " + booking.getCheckOut()
                    + "): annullare la prenotazione invece di fare il check-in");
        }
        Camera room = requireRoom(booking.getIdCamera());
        if (room.getStato() != StatoCamera.AVAILABLE) {
            throw new ConflictException("Check-in non possibile: camera " + room.getNumero()
                    + " in stato " + room.getStato() + " (non disponibile)");
        }
        booking.setStato(StatoPrenotazione.CHECKED_IN);
        bookings.update(booking);
        room.setStato(StatoCamera.OCCUPIED);
        rooms.update(room);
        LOGGER.info("event=CHECK_IN bookingId={} roomId={} guest={} staff={}",
                bookingId, room.getId(), booking.getNomeCliente(), actor.getUsername());
        return booking;
    }

    /**
     * Check-out of a CHECKED_IN booking (FR-23 / R7): the final invoice is
     * issued automatically, the booking becomes CHECKED_OUT and the room
     * TO_CLEAN.
     *
     * @return the issued invoice
     */
    public Fattura checkOut(Sessione session, long bookingId) {
        Utenti actor = access.requireRole(session, Ruolo.GESTORE, Ruolo.ADMIN);
        Prenotazione booking = requireBooking(bookingId);
        if (booking.getStato() != StatoPrenotazione.CHECKED_IN) {
            throw new ConflictException("Check-out non possibile con stato " + booking.getStato());
        }
        Fattura invoice = invoices.issue(booking);
        booking.setStato(StatoPrenotazione.CHECKED_OUT);
        bookings.update(booking);
        Camera room = requireRoom(booking.getIdCamera());
        StatoCamera previous = room.getStato();
        room.setStato(StatoCamera.TO_CLEAN);
        rooms.update(room);
        LOGGER.info("event=CHECK_OUT bookingId={} invoiceId={} roomId={} roomStatusBefore={} staff={}",
                bookingId, invoice.getId(), room.getId(), previous, actor.getUsername());
        return invoice;
    }

    private Prenotazione requireBooking(long bookingId) {
        return bookings.findById(bookingId)
                .orElseThrow(() -> new ValidationException("Prenotazione inesistente con id=" + bookingId));
    }

    private Camera requireRoom(long roomId) {
        return rooms.findById(roomId)
                .orElseThrow(() -> new ValidationException("Camera inesistente con id=" + roomId));
    }
}
