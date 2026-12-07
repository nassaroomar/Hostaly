package model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Line of an extra service added to a booking.
 */
public class PrenotazioneServizio {

    /**
     * Default constructor
     */
    public PrenotazioneServizio() {
    }

    private Long id;

    private int quantita;

    private BigDecimal prezzoUnitarioSnapshot;

    private LocalDateTime dataAddebito;

    /**
     * @return
     */
    public BigDecimal getSubtotale() {
        // TODO implement here
        return null;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public int getQuantita() {
        return quantita;
    }

    public void setQuantita(int quantita) {
        this.quantita = quantita;
    }

    public BigDecimal getPrezzoUnitarioSnapshot() {
        return prezzoUnitarioSnapshot;
    }

    public void setPrezzoUnitarioSnapshot(BigDecimal prezzoUnitarioSnapshot) {
        this.prezzoUnitarioSnapshot = prezzoUnitarioSnapshot;
    }

    public LocalDateTime getDataAddebito() {
        return dataAddebito;
    }

    public void setDataAddebito(LocalDateTime dataAddebito) {
        this.dataAddebito = dataAddebito;
    }
}
