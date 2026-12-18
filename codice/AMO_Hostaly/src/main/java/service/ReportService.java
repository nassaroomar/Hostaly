package service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import dao.BookingDao;
import dao.InvoiceDao;
import dao.RoomDao;
import enums.Ruolo;
import enums.StatoCamera;
import enums.StatoFatura;
import enums.StatoPrenotazione;
import model.Camera;
import model.Fattura;
import model.Prenotazione;
import model.Utenti;

/**
 * Reports and statistics (SRS FR-29 .. FR-31).
 *
 * <p>occupancy = sold nights / (sellable rooms * nights of the period),
 * where the sellable rooms are the rooms not under maintenance and the sold
 * nights come from CONFIRMED, CHECKED_IN and CHECKED_OUT bookings.</p>
 */
public class ReportService {

    private static final Logger LOGGER = LogManager.getLogger(ReportService.class);

    private static final List<StatoPrenotazione> COUNTED_STATUSES = List.of(
            StatoPrenotazione.CONFIRMED, StatoPrenotazione.CHECKED_IN, StatoPrenotazione.CHECKED_OUT);

    private final RoomDao rooms = RoomDao.getInstance();

    private final BookingDao bookings = BookingDao.getInstance();

    private final InvoiceDao invoices = InvoiceDao.getInstance();

    private final AccessControl access;

    private final Clock clock;

    public ReportService() {
        this(new AccessControl(), Clock.systemDefaultZone());
    }

    public ReportService(AccessControl access, Clock clock) {
        if (access == null || clock == null) {
            throw new ValidationException("Controllo accessi o clock non validi");
        }
        this.access = access;
        this.clock = clock;
    }

    // ------------------------------------------------------------------
    // Occupancy (FR-29, ADMIN)
    // ------------------------------------------------------------------

    /** Occupancy report of the period: ADMIN only. */
    public OccupancyReport occupancy(Sessione session, LocalDate from, LocalDate to) {
        access.requireAdmin(session);
        return computeOccupancy(from, to);
    }

    /** Occupancy computation without the role check, used by tests. */
    public OccupancyReport computeOccupancy(LocalDate from, LocalDate to) {
        if (from == null || to == null || !to.isAfter(from)) {
            throw new ValidationException("Intervallo date non valido per il report di occupazione");
        }
        long nights = ChronoUnit.DAYS.between(from, to);
        long sellableRooms = rooms.findAll().stream()
                .filter(room -> room.getStato() != StatoCamera.MAINTENANCE)
                .count();
        long availableRoomNights = sellableRooms * nights;

        long occupiedNights = 0;
        for (Prenotazione booking : bookings.findAll()) {
            if (!COUNTED_STATUSES.contains(booking.getStato())) {
                continue;
            }
            occupiedNights += overlapNights(booking, from, to);
        }
        BigDecimal rate = availableRoomNights == 0
                ? BigDecimal.ZERO
                : BigDecimal.valueOf(occupiedNights)
                        .multiply(BigDecimal.valueOf(100))
                        .divide(BigDecimal.valueOf(availableRoomNights), 2, RoundingMode.HALF_UP);
        LOGGER.debug("event=REPORT_OCCUPANCY from={} to={} sellableRooms={} roomNights={} soldNights={} rate={}",
                from, to, sellableRooms, availableRoomNights, occupiedNights, rate);
        return new OccupancyReport(from, to, sellableRooms, availableRoomNights, occupiedNights, rate);
    }

    private long overlapNights(Prenotazione booking, LocalDate from, LocalDate to) {
        LocalDate start = booking.getCheckIn().isAfter(from) ? booking.getCheckIn() : from;
        LocalDate end = booking.getCheckOut().isBefore(to) ? booking.getCheckOut() : to;
        if (!end.isAfter(start)) {
            return 0;
        }
        return ChronoUnit.DAYS.between(start, end);
    }

    public record OccupancyReport(LocalDate from, LocalDate to, long sellableRooms,
                                  long availableRoomNights, long occupiedNights,
                                  BigDecimal occupancyRate) {
    }

    // ------------------------------------------------------------------
    // Revenue (FR-30, ADMIN)
    // ------------------------------------------------------------------

    /** Total invoiced in [from, to], both ends included: ADMIN only. */
    public BigDecimal revenue(Sessione session, LocalDate from, LocalDate to) {
        access.requireAdmin(session);
        return computeRevenue(from, to);
    }

    public BigDecimal computeRevenue(LocalDate from, LocalDate to) {
        if (from == null || to == null || to.isBefore(from)) {
            throw new ValidationException("Intervallo date non valido per il report dei ricavi");
        }
        return invoicesInPeriod(from, to).stream()
                .map(Fattura::getTotale)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Amount still to be collected: issued but not paid invoices. */
    public BigDecimal outstandingRevenue() {
        return invoices.findAll().stream()
                .filter(invoice -> invoice.getStato() == StatoFatura.ISSUED)
                .map(Fattura::getTotale)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Monthly revenue of a year, 12 rows always returned: ADMIN only. */
    public List<MonthlyRevenue> monthlyRevenue(Sessione session, int year) {
        access.requireAdmin(session);
        return computeMonthlyRevenue(year);
    }

    public List<MonthlyRevenue> computeMonthlyRevenue(int year) {
        if (year < 1 || year > 9999) {
            throw new ValidationException("Anno non valido: " + year);
        }
        List<Fattura> all = invoices.findAll();
        List<MonthlyRevenue> result = new ArrayList<>();
        for (int month = 1; month <= 12; month++) {
            YearMonth current = YearMonth.of(year, month);
            List<Fattura> inMonth = all.stream()
                    .filter(invoice -> invoice.getDataEmissione() != null
                            && YearMonth.from(invoice.getDataEmissione()).equals(current))
                    .toList();
            BigDecimal total = inMonth.stream()
                    .map(Fattura::getTotale)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            result.add(new MonthlyRevenue(year, month, total, inMonth.size()));
        }
        return result;
    }

    public record MonthlyRevenue(int year, int month, BigDecimal revenue, int invoiceCount) {
    }

    /** Revenue aggregated by room number, descending: ADMIN only. */
    public List<RoomRevenue> revenueByRoom(Sessione session) {
        access.requireAdmin(session);
        return computeRevenueByRoom();
    }

    public List<RoomRevenue> computeRevenueByRoom() {
        Map<String, BigDecimal> totals = new HashMap<>();
        for (Fattura invoice : invoices.findAll()) {
            if (invoice.getNumeroCamera() == null) {
                continue;
            }
            totals.merge(invoice.getNumeroCamera(), invoice.getTotale(), BigDecimal::add);
        }
        List<RoomRevenue> result = new ArrayList<>();
        totals.forEach((roomNumber, total) -> result.add(new RoomRevenue(roomNumber, total)));
        result.sort((left, right) -> {
            int byRevenue = right.revenue().compareTo(left.revenue());
            return byRevenue != 0 ? byRevenue : left.roomNumber().compareTo(right.roomNumber());
        });
        LOGGER.debug("event=REPORT_ROOM_REVENUE rooms={}", result.size());
        return result;
    }

    public record RoomRevenue(String roomNumber, BigDecimal revenue) {
    }

    private List<Fattura> invoicesInPeriod(LocalDate from, LocalDate to) {
        return invoices.findAll().stream()
                .filter(invoice -> invoice.getDataEmissione() != null
                        && !invoice.getDataEmissione().toLocalDate().isBefore(from)
                        && !invoice.getDataEmissione().toLocalDate().isAfter(to))
                .toList();
    }

    // ------------------------------------------------------------------
    // Dashboard (FR-31, GESTORE and ADMIN)
    // ------------------------------------------------------------------

    /** Daily operational dashboard, arrivals and departures based on the clock. */
    public DashboardStats dashboard(Sessione session) {
        Utenti actor = access.requireRole(session, Ruolo.GESTORE, Ruolo.ADMIN);
        LocalDate today = LocalDate.now(clock);
        List<Prenotazione> all = bookings.findAll();
        Map<StatoCamera, Long> roomStates = roomStatusDistribution();
        Map<StatoPrenotazione, Long> bookingStates = bookingStatusCounts();

        long arrivals = all.stream()
                .filter(booking -> today.equals(booking.getCheckIn()))
                .filter(booking -> booking.getStato() == StatoPrenotazione.CONFIRMED
                        || booking.getStato() == StatoPrenotazione.CHECKED_IN)
                .count();
        long departures = all.stream()
                .filter(booking -> today.equals(booking.getCheckOut())
                        && booking.getStato() == StatoPrenotazione.CHECKED_IN)
                .count();
        DashboardStats stats = new DashboardStats(
                bookingStates.getOrDefault(StatoPrenotazione.PENDING, 0L),
                arrivals,
                departures,
                bookingStates.getOrDefault(StatoPrenotazione.CHECKED_IN, 0L),
                roomStates.getOrDefault(StatoCamera.AVAILABLE, 0L),
                roomStates.getOrDefault(StatoCamera.OCCUPIED, 0L),
                roomStates.getOrDefault(StatoCamera.TO_CLEAN, 0L),
                roomStates.getOrDefault(StatoCamera.MAINTENANCE, 0L));
        LOGGER.debug("event=REPORT_DASHBOARD user={} pending={} arrivals={} departures={}",
                actor.getUsername(), stats.pendingRequests(), stats.arrivalsToday(), stats.departuresToday());
        return stats;
    }

    public record DashboardStats(long pendingRequests, long arrivalsToday, long departuresToday,
                                 long guestsInHouse, long availableRooms, long occupiedRooms,
                                 long dirtyRooms, long maintenanceRooms) {
    }

    /** Distribution of the rooms by operational state. */
    public Map<StatoCamera, Long> roomStatusDistribution() {
        Map<StatoCamera, Long> result = new EnumMap<>(StatoCamera.class);
        for (StatoCamera stato : StatoCamera.values()) {
            result.put(stato, 0L);
        }
        for (Camera room : rooms.findAll()) {
            result.merge(room.getStato(), 1L, Long::sum);
        }
        return result;
    }

    /** Number of bookings per state. */
    public Map<StatoPrenotazione, Long> bookingStatusCounts() {
        Map<StatoPrenotazione, Long> result = new EnumMap<>(StatoPrenotazione.class);
        for (StatoPrenotazione stato : StatoPrenotazione.values()) {
            result.put(stato, 0L);
        }
        for (Prenotazione booking : bookings.findAll()) {
            result.merge(booking.getStato(), 1L, Long::sum);
        }
        return result;
    }
}
