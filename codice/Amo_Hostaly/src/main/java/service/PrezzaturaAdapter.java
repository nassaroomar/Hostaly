package service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import model.Camera;
import model.Preventivo;
import model.Stagione;

/**
 * Object Adapter of the pricing engine (Adapter pattern).
 *
 * Target   : {@link MotorePrezzatura} (the contract expected by the booking
 *            flow and by the quote generation).
 * Adaptee  : {@link PricingService}, the existing nightly tariff calculator,
 *            whose API (nightlyRate / stayTotal) is not in the form the
 *            booking flow needs.
 * Adapter  : this class, which delegates every call to the adaptee and adds
 *            the analytical quote per night (base price, season, factor,
 *            final rate) for a specific date range.
 */
public final class PrezzaturaAdapter implements MotorePrezzatura {

    private final PricingService pricing;

    private final Clock clock;

    public PrezzaturaAdapter() {
        this(new PricingService(), Clock.systemDefaultZone());
    }

    public PrezzaturaAdapter(PricingService pricing, Clock clock) {
        if (pricing == null || clock == null) {
            throw new ValidationException("Motore di prezzatura o clock non validi");
        }
        this.pricing = pricing;
        this.clock = clock;
    }

    @Override
    public BigDecimal nightlyRate(Camera room, LocalDate night) {
        return pricing.nightlyRate(room, night);
    }

    @Override
    public BigDecimal stayTotal(Camera room, LocalDate checkIn, LocalDate checkOut) {
        return pricing.stayTotal(room, checkIn, checkOut);
    }

    /**
     * Quote of the stay [checkIn, checkOut): one row per night carrying the
     * base price, the season covering the night, its multiplicative factor
     * and the applied rate (base x factor, rounded to 2 decimals).
     */
    @Override
    public Preventivo quote(Camera room, LocalDate checkIn, LocalDate checkOut) {
        if (room == null) {
            throw new ValidationException("Camera non valida per il calcolo del preventivo");
        }
        if (checkIn == null || checkOut == null || !checkIn.isBefore(checkOut)) {
            throw new ValidationException("Intervallo date non valido per il preventivo: "
                    + checkIn + " -> " + checkOut);
        }
        List<Preventivo.RigaNotte> righe = new ArrayList<>();
        BigDecimal base = room.getPrezzoBase().setScale(2, RoundingMode.HALF_UP);
        for (LocalDate night = checkIn; night.isBefore(checkOut); night = night.plusDays(1)) {
            Stagione season = pricing.stagioneDelGiorno(night);
            righe.add(new Preventivo.RigaNotte(
                    night,
                    base,
                    season == null ? null : season.getNome(),
                    season == null ? 1.00 : season.getMoltiplicatore(),
                    pricing.nightlyRate(room, night)));
        }
        return new Preventivo(room.getId(), room.getNumero(), checkIn, checkOut,
                LocalDateTime.now(clock), righe);
    }

    /** The underlying pricing engine, exposed for diagnostics. */
    public PricingService getAdaptee() {
        return pricing;
    }
}
