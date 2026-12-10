package service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import dao.BookingServiceLineDao;
import dao.InvoiceDao;
import dao.InvoiceLineDao;
import dao.RoomDao;
import enums.Ruolo;
import enums.StatoFatura;
import model.Camera;
import model.Fattura;
import model.Prenotazione;
import model.PrenotazioneServizio;
import model.RigaFattura;
import model.Utenti;

/**
 * Invoice emission and payment (SRS FR-23 .. FR-25, rule R7).
 *
 * total = seasonal stay (night by night) + extra services at snapshot price
 * + penalty, minus discount.
 */
public class InvoiceService {

    private static final Logger LOGGER = LogManager.getLogger(InvoiceService.class);

    private final InvoiceDao invoices = InvoiceDao.getInstance();
    private final InvoiceLineDao lines = InvoiceLineDao.getInstance();
    private final BookingServiceLineDao serviceLines = BookingServiceLineDao.getInstance();
    private final RoomDao rooms = RoomDao.getInstance();
    private final PricingService pricing;
    private final AccessControl access;
    private final Clock clock;

    public InvoiceService() {
        this(new PricingService(), new AccessControl(), Clock.systemDefaultZone());
    }

    public InvoiceService(PricingService pricing, AccessControl access, Clock clock) {
        this.pricing = pricing;
        this.access = access;
        this.clock = clock;
    }

    /**
     * Computes the invoice of a booking without saving it: analytical lines
     * for every night (seasonal rate) and for every extra service at its
     * snapshot price (FR-24).
     */
    public Fattura preview(Prenotazione booking) {
        if (booking == null) {
            throw new ValidationException("Prenotazione non valida");
        }
        Camera room = room(booking);
        Fattura invoice = new Fattura(booking.getId(), booking.getIdCliente(), booking.getNomeCliente(),
                room.getNumero(), booking.getCheckIn(), booking.getCheckOut(),
                LocalDateTime.now(clock), BigDecimal.ZERO, booking.calcolaPenale(),
                BigDecimal.ZERO, StatoFatura.ISSUED);

        BigDecimal stay = BigDecimal.ZERO;
        for (PricingService.FasciaTariffa fascia
                : pricing.rateBreakdown(room, booking.getCheckIn(), booking.getCheckOut())) {
            invoice.aggiungiRiga(new RigaFattura(RigaFattura.TIPO_ROOM,
                    "Camera " + room.getNumero() + " - " + fascia.notti() + " notti a "
                            + fascia.tariffa().toPlainString(),
                    fascia.notti(), fascia.tariffa(), null));
            stay = stay.add(fascia.tariffa().multiply(BigDecimal.valueOf(fascia.notti())));
        }

        BigDecimal services = BigDecimal.ZERO;
        for (PrenotazioneServizio riga : serviceLines.findByBookingId(booking.getId())) {
            invoice.aggiungiRiga(new RigaFattura(RigaFattura.TIPO_SERVICE, riga.getNomeServizio(),
                    riga.getQuantita(), riga.getPrezzoUnitarioSnapshot(), riga.getDataServizio()));
            services = services.add(riga.getSubtotale());
        }

        // a cancellation penalty is carried by the invoices.penalty column
        // (FR-19): the data model documents only ROOM / SERVICE line kinds
        BigDecimal penalty = booking.calcolaPenale();

        BigDecimal discount = invoice.getSconto() == null ? BigDecimal.ZERO : invoice.getSconto();
        invoice.setImportoCamera(stay);
        invoice.setImportoServizi(services);
        invoice.setTotale(stay.add(services).add(penalty).subtract(discount));
        return invoice;
    }

    /**
     * Issues (and saves) the final invoice of the stay at check-out
     * (FR-23 / FR-24). One invoice per booking only.
     */
    public Fattura issue(Prenotazione booking) {
        requireNoInvoice(booking);
        Fattura invoice = preview(booking);
        save(invoice);
        LOGGER.info("event=INVOICE_ISSUED invoiceId={} bookingId={} total={}",
                invoice.getId(), booking.getId(), invoice.getTotale());
        return invoice;
    }

    /**
     * Issues the penalty invoice of a late cancellation (FR-19): the invoice
     * row carries the amount in the penalty and total columns, state ISSUED.
     * The data model documents no penalty line kind (only ROOM / SERVICE).
     */
    public Fattura issuePenalty(Prenotazione booking, BigDecimal penalty) {
        if (penalty == null || penalty.signum() <= 0) {
            throw new ValidationException("Importo della penale non valido");
        }
        requireNoInvoice(booking);
        Camera room = room(booking);
        Fattura invoice = new Fattura(booking.getId(), booking.getIdCliente(), booking.getNomeCliente(),
                room.getNumero(), booking.getCheckIn(), booking.getCheckOut(),
                LocalDateTime.now(clock), BigDecimal.ZERO, penalty, penalty, StatoFatura.ISSUED);
        invoice.setImportoCamera(BigDecimal.ZERO);
        invoice.setImportoServizi(BigDecimal.ZERO);
        save(invoice);
        LOGGER.warn("event=INVOICE_PENALTY_ISSUED invoiceId={} bookingId={} penalty={}",
                invoice.getId(), booking.getId(), penalty);
        return invoice;
    }

    /** Invoice already issued for the given booking, if any. */
    public Fattura findByBooking(long bookingId) {
        return invoices.findByBookingId(bookingId)
                .orElseThrow(() -> new ValidationException(
                        "Fattura inesistente per la prenotazione id=" + bookingId));
    }

    public Fattura findById(long invoiceId) {
        return invoices.findById(invoiceId)
                .orElseThrow(() -> new ValidationException("Fattura inesistente con id=" + invoiceId));
    }

    public List<Fattura> findAll() {
        return invoices.findAll();
    }

    /**
     * Registers the payment of an issued invoice: state ISSUED -> PAID with
     * payment timestamp (FR-25, reception staff only).
     */
    public Fattura recordPayment(Sessione session, long invoiceId) {
        Utenti actor = access.requireRole(session, Ruolo.GESTORE, Ruolo.ADMIN);
        Fattura invoice = findById(invoiceId);
        if (invoice.getStato() == StatoFatura.PAID) {
            throw new ConflictException("La fattura id=" + invoiceId + " e' gia' stata pagata");
        }
        invoice.setDataPagamento(LocalDateTime.now(clock));
        invoice.segnaComePagata();
        invoices.update(invoice);
        LOGGER.info("event=INVOICE_PAID invoiceId={} total={} user={}",
                invoiceId, invoice.getTotale(), actor.getUsername());
        return invoice;
    }

    private void requireNoInvoice(Prenotazione booking) {
        if (invoices.findByBookingId(booking.getId()).isPresent()) {
            throw new ConflictException("Fattura gia' emessa per la prenotazione id=" + booking.getId());
        }
    }

    private void save(Fattura invoice) {
        invoices.insert(invoice);
        for (RigaFattura riga : invoice.getRighe()) {
            riga.setIdFattura(invoice.getId());
            lines.insert(riga);
        }
    }

    private Camera room(Prenotazione booking) {
        return rooms.findById(booking.getIdCamera())
                .orElseThrow(() -> new ValidationException("Camera inesistente con id=" + booking.getIdCamera()));
    }
}
