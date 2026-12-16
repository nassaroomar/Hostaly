package model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Quote (preventivo) of a stay on a specific date range: analytical
 * breakdown night by night with base price, season factor and final rate.
 *
 * It is the result of the pricing engine (SRS FR-08, FR-10, FR-11, FR-12):
 * for every night the applied price is {@code base price x season factor},
 * so the total is always the sum of the nightly rows.
 */
public final class Preventivo {

    private static final DateTimeFormatter FORMAT_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /**
     * One priced night of the stay: the base price of the room, the season
     * covering the night (null when none applies) with its multiplicative
     * factor, and the resulting nightly rate.
     */
    public record RigaNotte(LocalDate data, BigDecimal prezzoBase, String stagione,
                            double fattoreStagione, BigDecimal prezzo) {

        /** True when the night falls inside an active season. */
        public boolean inStagione() {
            return stagione != null;
        }

        /** Textual recap of the night, used by the interactive rate tool (FR-12). */
        @Override
        public String toString() {
            String stagioneTesto = inStagione()
                    ? stagione + " (x" + formatFactor(fattoreStagione) + ")"
                    : "nessuna stagione (x1)";
            return FORMAT_DATE.format(data) + " - base " + prezzoBase.toPlainString()
                    + " - " + stagioneTesto + " - " + prezzo.toPlainString();
        }

        private static String formatFactor(double factor) {
            return BigDecimal.valueOf(factor).stripTrailingZeros().toPlainString();
        }
    }

    private final long idCamera;

    private final String numeroCamera;

    private final LocalDate checkIn;

    private final LocalDate checkOut;

    private final LocalDateTime calcolatoIl;

    private final List<RigaNotte> righe;

    private final BigDecimal totale;

    public Preventivo(long idCamera, String numeroCamera, LocalDate checkIn, LocalDate checkOut,
                      LocalDateTime calcolatoIl, List<RigaNotte> righe) {
        this.idCamera = idCamera;
        this.numeroCamera = numeroCamera;
        this.checkIn = checkIn;
        this.checkOut = checkOut;
        this.calcolatoIl = calcolatoIl;
        this.righe = Collections.unmodifiableList(new ArrayList<>(righe == null ? List.of() : righe));
        BigDecimal somma = BigDecimal.ZERO;
        for (RigaNotte riga : this.righe) {
            somma = somma.add(riga.prezzo());
        }
        this.totale = somma.setScale(2, RoundingMode.HALF_UP);
    }

    /** Number of priced nights of the stay. */
    public int getNotti() {
        return righe.size();
    }

    /** Total of the quote: sum of every nightly rate. */
    public BigDecimal getTotale() {
        return totale;
    }

    /** Nightly rows in chronological order. */
    public List<RigaNotte> getRighe() {
        return righe;
    }

    /** Row of the given night, or null when the night is outside the stay. */
    public RigaNotte rigaPerData(LocalDate data) {
        for (RigaNotte riga : righe) {
            if (riga.data().equals(data)) {
                return riga;
            }
        }
        return null;
    }

    public long getIdCamera() {
        return idCamera;
    }

    public String getNumeroCamera() {
        return numeroCamera;
    }

    public LocalDate getCheckIn() {
        return checkIn;
    }

    public LocalDate getCheckOut() {
        return checkOut;
    }

    public LocalDateTime getCalcolatoIl() {
        return calcolatoIl;
    }

    @Override
    public String toString() {
        return "Preventivo camera " + numeroCamera + ": " + getNotti() + " notti dal "
                + FORMAT_DATE.format(checkIn) + " al " + FORMAT_DATE.format(checkOut)
                + " - totale " + totale.toPlainString() + " EUR";
    }
}
