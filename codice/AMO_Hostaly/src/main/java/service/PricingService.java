package service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dao.SeasonDao;
import model.Camera;
import model.Stagione;

/**
 * Nightly tariff calculation with seasonal factors (SRS FR-08, FR-11, FR-24).
 *
 * nightly rate = base price * season factor when the night falls inside an
 * active season, otherwise the base price itself.
 */
public class PricingService {

    /**
     * Group of nights billed at the same nightly rate, used to build the
     * analytical invoice lines (FR-24).
     */
    public record FasciaTariffa(int notti, BigDecimal tariffa) {
    }

    private final SeasonDao seasons = SeasonDao.getInstance();

    /** Rate of a single night, season factor applied when applicable. */
    public BigDecimal nightlyRate(Camera room, LocalDate night) {
        if (room == null || room.getPrezzoBase() == null || night == null) {
            throw new ValidationException("Camera o data non valide per il calcolo della tariffa");
        }
        BigDecimal rate = room.getPrezzoBase();
        Stagione season = stagioneDelGiorno(night);
        if (season != null) {
            rate = rate.multiply(BigDecimal.valueOf(season.getMoltiplicatore()));
        }
        return rate.setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Season covering the given night, or null when no active season
     * applies: the quote uses it to show which factor produced each rate.
     */
    public Stagione stagioneDelGiorno(LocalDate night) {
        if (night == null) {
            return null;
        }
        return seasons.findAll().stream()
                .filter(s -> s.applicabileA(night))
                .findFirst()
                .orElse(null);
    }

    /** Total of the stay, priced night by night. */
    public BigDecimal stayTotal(Camera room, LocalDate checkIn, LocalDate checkOut) {
        BigDecimal total = BigDecimal.ZERO;
        for (LocalDate night : nights(checkIn, checkOut)) {
            total = total.add(nightlyRate(room, night));
        }
        return total;
    }

    /** Nights grouped by applied rate, in chronological order of rate. */
    public List<FasciaTariffa> rateBreakdown(Camera room, LocalDate checkIn, LocalDate checkOut) {
        Map<BigDecimal, Integer> counts = new LinkedHashMap<>();
        for (LocalDate night : nights(checkIn, checkOut)) {
            counts.merge(nightlyRate(room, night), 1, Integer::sum);
        }
        List<FasciaTariffa> breakdown = new ArrayList<>();
        counts.forEach((rate, count) -> breakdown.add(new FasciaTariffa(count, rate)));
        return breakdown;
    }

    /** Every night of the stay [checkIn, checkOut), empty when inverted. */
    private List<LocalDate> nights(LocalDate checkIn, LocalDate checkOut) {
        List<LocalDate> nights = new ArrayList<>();
        if (checkIn == null || checkOut == null || !checkIn.isBefore(checkOut)) {
            return nights;
        }
        for (LocalDate night = checkIn; night.isBefore(checkOut); night = night.plusDays(1)) {
            nights.add(night);
        }
        return nights;
    }
}
