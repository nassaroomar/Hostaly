package model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import enums.CategoriaServizio;

/**
 * Line of an extra service added to a booking: the catalogue price is
 * frozen as a snapshot when the service is loaded (rule R8).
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

    private long idPrenotazione;

    private long idServizio;

    private String nomeServizio;

    private CategoriaServizio categoria;

    private LocalDate dataServizio;

    private String aggiuntoDa;

    /**
     * @return quantity * snapshot unit price
     */
    public BigDecimal getSubtotale() {
        if (prezzoUnitarioSnapshot == null) {
            return BigDecimal.ZERO;
        }
        return prezzoUnitarioSnapshot.multiply(BigDecimal.valueOf(quantita));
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

    public long getIdPrenotazione() {
        return idPrenotazione;
    }

    public void setIdPrenotazione(long idPrenotazione) {
        this.idPrenotazione = idPrenotazione;
    }

    public long getIdServizio() {
        return idServizio;
    }

    public void setIdServizio(long idServizio) {
        this.idServizio = idServizio;
    }

    public String getNomeServizio() {
        return nomeServizio;
    }

    public void setNomeServizio(String nomeServizio) {
        this.nomeServizio = nomeServizio;
    }

    public CategoriaServizio getCategoria() {
        return categoria;
    }

    public void setCategoria(CategoriaServizio categoria) {
        this.categoria = categoria;
    }

    public LocalDate getDataServizio() {
        return dataServizio;
    }

    public void setDataServizio(LocalDate dataServizio) {
        this.dataServizio = dataServizio;
    }

    public String getAggiuntoDa() {
        return aggiuntoDa;
    }

    public void setAggiuntoDa(String aggiuntoDa) {
        this.aggiuntoDa = aggiuntoDa;
    }
}
