package service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import dao.BookingDao;
import dao.RoomDao;
import enums.Ruolo;
import enums.StatoPrenotazione;
import model.Camera;
import model.EsitoCancellazione;
import model.Prenotazione;
import model.Utenti;

/**
 * Cancellation policy (SRS FR-19, FR-20, FR-34, rule R5):
 *
 * - a PENDING request is always free of charge;
 * - a CONFIRMED booking is free until 24 hours before the standard
 *   check-in time (15:00 of the arrival day), afterwards a penalty equal
 *   to the tariff of the first night applies and a penalty invoice is
 *   issued;
 * - a no-show is handled as a late cancellation with reason "No-Show".
 *
 * All time checks use the injectable Clock (SRS section 1).
 */
public class CancellationPolicyService {

    private static final Logger LOGGER = LogManager.getLogger(CancellationPolicyService.class);

    /** Free cancellation window, hours before the check-in time. */
    public static final int FREE_CANCELLATION_HOURS = 24;

    /** Standard check-in time of the structure. */
    public static final LocalTime CHECK_IN_TIME = LocalTime.of(15, 0);

    private final BookingDao bookings = BookingDao.getInstance();
    private final RoomDao rooms = RoomDao.getInstance();
    private final PricingService pricing;
    private final InvoiceService invoices;
    private final AccessControl access;
    private final Clock clock;

    public CancellationPolicyService() {
        this(new PricingService(), new InvoiceService(), new AccessControl(), Clock.systemDefaultZone());
    }

    public CancellationPolicyService(PricingService pricing, InvoiceService invoices,
                                     AccessControl access, Clock clock) {
        this.pricing = pricing;
        this.invoices = invoices;
        this.access = access;
        this.clock = clock;
    }

    /** Last instant for a free cancellation: check-in (15:00) minus 24h. */
    public static LocalDateTime freeCancellationDeadline(LocalDate checkIn) {
        return checkIn.atTime(CHECK_IN_TIME).minusHours(FREE_CANCELLATION_HOURS);
    }

    /** True while a CONFIRMED booking can still be cancelled for free. */
    public boolean isFreeCancellationAt(LocalDate checkIn, LocalDateTime moment) {
        return checkIn != null && moment != null && moment.isBefore(freeCancellationDeadline(checkIn));
    }

    /**
     * Preview of the cancellation outcome (FR-20): free of charge or the
     * exact penalty amount, without changing anything.
     */
    public EsitoCancellazione preview(Sessione session, long bookingId) {
        Utenti actor = access.requireAuthenticated(session);
        Prenotazione booking = requireBooking(bookingId);
        requireOwnerOrStaff(actor, booking);
        Decision decision = decide(booking);
        return new EsitoCancellazione(booking, decision.penalty(), decision.free(), message(decision));
    }

    /**
     * Cancels a booking applying the R5 policy (FR-19): free for PENDING
     * and for CONFIRMED bookings inside the 24 hours window, otherwise the
     * first night is charged with a penalty invoice.
     */
    public EsitoCancellazione cancel(Sessione session, long bookingId, String reason) {
        Utenti actor = access.requireAuthenticated(session);
        Prenotazione booking = requireBooking(bookingId);
        requireOwnerOrStaff(actor, booking);
        return doCancel(booking, actor, decide(booking), reason);
    }

    /**
     * No-show of a CONFIRMED booking (FR-34): late cancellation with reason
     * "No-Show" and mandatory penalty equal to the first night; the camera
     * was never occupied, so nothing has to be released.
     */
    public EsitoCancellazione recordNoShow(Sessione session, long bookingId) {
        Utenti actor = access.requireRole(session, Ruolo.GESTORE, Ruolo.ADMIN);
        Prenotazione booking = requireBooking(bookingId);
        if (booking.getStato() != StatoPrenotazione.CONFIRMED) {
            throw new ConflictException("Il no-show e' registrabile solo su prenotazioni CONFIRMED"
                    + " (stato attuale: " + booking.getStato() + ")");
        }
        return doCancel(booking, actor, new Decision(false, firstNightRate(booking)), "No-Show");
    }

    // ------------------------------------------------------------------
    // Internals
    // ------------------------------------------------------------------

    private EsitoCancellazione doCancel(Prenotazione booking, Utenti actor, Decision decision, String reason) {
        booking.setStato(StatoPrenotazione.CANCELLED);
        booking.setDataAnnullamento(LocalDateTime.now(clock));
        booking.setAnnullataDa(actor.getUsername());
        booking.setPenale(decision.penalty());
        if (reason != null && !reason.isBlank()) {
            booking.setNota(appendReason(booking.getNota(), reason.trim()));
        }
        bookings.update(booking);
        if (!decision.free()) {
            invoices.issuePenalty(booking, decision.penalty());
        }
        LOGGER.info("event=BOOKING_CANCELLED bookingId={} user={} freeOfCharge={} penalty={} reason={}",
                booking.getId(), actor.getUsername(), decision.free(), decision.penalty(),
                reason == null ? "" : reason);
        return new EsitoCancellazione(booking, decision.penalty(), decision.free(), message(decision));
    }

    /** R5: how a cancellation of this booking would be scored. */
    private Decision decide(Prenotazione booking) {
        if (booking.getStato() == StatoPrenotazione.PENDING) {
            // never confirmed -> always free of charge (R5)
            return new Decision(true, BigDecimal.ZERO);
        }
        if (booking.getStato() != StatoPrenotazione.CONFIRMED) {
            throw new ConflictException("La prenotazione id=" + booking.getId()
                    + " non e' annullabile (stato attuale: " + booking.getStato() + ")");
        }
        if (isFreeCancellationAt(booking.getCheckIn(), LocalDateTime.now(clock))) {
            return new Decision(true, BigDecimal.ZERO);
        }
        return new Decision(false, firstNightRate(booking));
    }

    /** Tariff of the first night of the stay, seasonal factor included. */
    private BigDecimal firstNightRate(Prenotazione booking) {
        Camera room = rooms.findById(booking.getIdCamera())
                .orElseThrow(() -> new ValidationException("Camera inesistente con id=" + booking.getIdCamera()));
        return pricing.nightlyRate(room, booking.getCheckIn());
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

    private Prenotazione requireBooking(long bookingId) {
        return bookings.findById(bookingId)
                .orElseThrow(() -> new ValidationException("Prenotazione inesistente con id=" + bookingId));
    }

    private static String appendReason(String nota, String reason) {
        String formatted = "annullata: " + reason;
        if (nota == null || nota.isBlank()) {
            return formatted;
        }
        return nota + "; " + formatted;
    }

    private static String message(Decision decision) {
        if (decision.free()) {
            return "Cancellazione gratuita";
        }
        return "Applicata penale di " + decision.penalty().toPlainString()
                + " EUR (entro " + FREE_CANCELLATION_HOURS + "h dal check-in)";
    }

    /** Outcome of the R5 rule for a single cancellation. */
    private record Decision(boolean free, BigDecimal penalty) {
    }
}
