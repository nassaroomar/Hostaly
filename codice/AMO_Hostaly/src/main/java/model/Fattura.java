package model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import enums.StatoFatura;

/**
 * Invoice issued at check out. Generated from the class diagram and
 * completed with the fields that existed in the previous Invoice model.
 */
public class Fattura {

    /**
     * Default constructor
     */
    public Fattura() {
    }

    /**
     * @param idPrenotazione
     * @param idCliente
     * @param nomeCliente
     * @param numeroCamera
     * @param checkIn
     * @param checkOut
     * @param dataEmissione
     * @param sconto
     * @param penale
     * @param totale
     * @param stato
     */
    public Fattura(long idPrenotazione, long idCliente, String nomeCliente, String numeroCamera,
                   LocalDate checkIn, LocalDate checkOut, LocalDateTime dataEmissione,
                   BigDecimal sconto, BigDecimal penale, BigDecimal totale, StatoFatura stato) {
        this.idPrenotazione = idPrenotazione;
        this.idCliente = idCliente;
        this.nomeCliente = nomeCliente;
        this.numeroCamera = numeroCamera;
        this.checkIn = checkIn;
        this.checkOut = checkOut;
        this.dataEmissione = dataEmissione;
        this.sconto = sconto;
        this.penale = penale;
        this.totale = totale;
        this.stato = stato;
    }

    private Long id;

    private String numeroFattura;

    private LocalDateTime dataEmissione;

    private BigDecimal importoCamera;

    private BigDecimal importoServizi;

    private BigDecimal sconto;

    private BigDecimal penale;

    private BigDecimal totale;

    private StatoFatura stato;

    private long idPrenotazione;

    private long idCliente;

    private String nomeCliente;

    private String numeroCamera;

    private LocalDate checkIn;

    private LocalDate checkOut;

    private LocalDateTime dataPagamento;

    /**
     * Analytical lines of the invoice (room nights, services, penalty).
     */
    private final List<RigaFattura> righe = new ArrayList<>();

    /**
     * Marks the invoice as paid, recording the payment time when missing.
     */
    public void segnaComePagata() {
        this.stato = StatoFatura.PAID;
        if (this.dataPagamento == null) {
            this.dataPagamento = LocalDateTime.now();
        }
    }

    /**
     * Adds an analytical line to the invoice.
     *
     * @param riga
     */
    public void aggiungiRiga(RigaFattura riga) {
        if (riga != null) {
            righe.add(riga);
        }
    }

    public List<RigaFattura> getRighe() {
        return righe;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNumeroFattura() {
        return numeroFattura;
    }

    public void setNumeroFattura(String numeroFattura) {
        this.numeroFattura = numeroFattura;
    }

    public LocalDateTime getDataEmissione() {
        return dataEmissione;
    }

    public void setDataEmissione(LocalDateTime dataEmissione) {
        this.dataEmissione = dataEmissione;
    }

    public BigDecimal getImportoCamera() {
        return importoCamera;
    }

    public void setImportoCamera(BigDecimal importoCamera) {
        this.importoCamera = importoCamera;
    }

    public BigDecimal getImportoServizi() {
        return importoServizi;
    }

    public void setImportoServizi(BigDecimal importoServizi) {
        this.importoServizi = importoServizi;
    }

    public BigDecimal getSconto() {
        return sconto;
    }

    public void setSconto(BigDecimal sconto) {
        this.sconto = sconto;
    }

    public BigDecimal getPenale() {
        return penale;
    }

    public void setPenale(BigDecimal penale) {
        this.penale = penale;
    }

    public BigDecimal getTotale() {
        return totale;
    }

    public void setTotale(BigDecimal totale) {
        this.totale = totale;
    }

    public StatoFatura getStato() {
        return stato;
    }

    public void setStato(StatoFatura stato) {
        this.stato = stato;
    }

    public long getIdPrenotazione() {
        return idPrenotazione;
    }

    public void setIdPrenotazione(long idPrenotazione) {
        this.idPrenotazione = idPrenotazione;
    }

    public long getIdCliente() {
        return idCliente;
    }

    public void setIdCliente(long idCliente) {
        this.idCliente = idCliente;
    }

    public String getNomeCliente() {
        return nomeCliente;
    }

    public void setNomeCliente(String nomeCliente) {
        this.nomeCliente = nomeCliente;
    }

    public String getNumeroCamera() {
        return numeroCamera;
    }

    public void setNumeroCamera(String numeroCamera) {
        this.numeroCamera = numeroCamera;
    }

    public LocalDate getCheckIn() {
        return checkIn;
    }

    public void setCheckIn(LocalDate checkIn) {
        this.checkIn = checkIn;
    }

    public LocalDate getCheckOut() {
        return checkOut;
    }

    public void setCheckOut(LocalDate checkOut) {
        this.checkOut = checkOut;
    }

    public LocalDateTime getDataPagamento() {
        return dataPagamento;
    }

    public void setDataPagamento(LocalDateTime dataPagamento) {
        this.dataPagamento = dataPagamento;
    }

    @Override
    public String toString() {
        return "Fattura " + id + " (" + stato + ")";
    }
}
