package model;

import java.math.BigDecimal;

/**
 * Outcome of a cancellation request (SRS FR-19 / FR-20): whether the
 * cancellation is free of charge and, when it is not, the exact penalty
 * applied (cost of the first night).
 */
public class EsitoCancellazione {

    /**
     * @param prenotazione
     * @param penale
     * @param gratuito
     * @param messaggio
     */
    public EsitoCancellazione(Prenotazione prenotazione, BigDecimal penale, boolean gratuito, String messaggio) {
        this.prenotazione = prenotazione;
        this.penale = penale == null ? BigDecimal.ZERO : penale;
        this.gratuito = gratuito;
        this.messaggio = messaggio;
    }

    private final Prenotazione prenotazione;

    private final BigDecimal penale;

    private final boolean gratuito;

    private final String messaggio;

    public Prenotazione getPrenotazione() {
        return prenotazione;
    }

    public BigDecimal getPenale() {
        return penale;
    }

    /** True when no penalty is applied (free cancellation). */
    public boolean isGratuito() {
        return gratuito;
    }

    public String getMessaggio() {
        return messaggio;
    }

    @Override
    public String toString() {
        return (gratuito ? "Gratuita" : "Penale " + penale) + " - " + messaggio;
    }
}
