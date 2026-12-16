package service;

import java.math.BigDecimal;
import java.time.LocalDate;

import model.Camera;
import model.Preventivo;

/**
 * Contract of the pricing engine consumed by the booking flow
 * (SRS FR-08, FR-10, FR-11, FR-12).
 *
 * nightly rate = base price x season factor for every night of the stay,
 * and the quote of a stay on a specific date range.
 *
 * BookingService depends only on this interface: the concrete engine
 * (service.PricingService, which exposes no such contract) is plugged in
 * through {@link PrezzaturaAdapter} (Adapter pattern), so the engine can be
 * replaced or faked in tests without touching the booking logic.
 */
public interface MotorePrezzatura {

    /** Rate of a single night, season factor applied when applicable. */
    BigDecimal nightlyRate(Camera room, LocalDate night);

    /** Total of the stay, priced night by night. */
    BigDecimal stayTotal(Camera room, LocalDate checkIn, LocalDate checkOut);

    /** Analytical quote of the stay on the given date range. */
    Preventivo quote(Camera room, LocalDate checkIn, LocalDate checkOut);
}
