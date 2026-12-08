package model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import enums.StatoPrenotazione;

/**
 * Booking of a room. Generated from the class diagram and completed
 * with the fields that existed in the previous Booking model.
 */
public class Prenotazione {

    /**
     * Default constructor
     */
    public Prenotazione() {
    }

    /**
     * @param idCliente
     * @param nomeCliente
     * @param idCamera
     * @param checkIn
     * @param checkOut
     * @param stato
     * @param dataCreazione
     * @param nota
     */
    public Prenotazione(long idCliente, String nomeCliente, long idCamera, LocalDate checkIn, LocalDate checkOut,
                        StatoPrenotazione stato, LocalDateTime dataCreazione, String nota) {
        this.idCliente = idCliente;
        this.nomeCliente = nomeCliente;
        this.idCamera = idCamera;
        this.checkIn = checkIn;
        this.checkOut = checkOut;
        this.stato = stato;
        this.dataCreazione = dataCreazione;
        this.penale = BigDecimal.ZERO;
        this.nota = nota;
    }

    private long id;

    private LocalDate checkIn;

    private LocalDate checkOut;

    private StatoPrenotazione stato;

    private BigDecimal prezzoCameraTotale;

    private BigDecimal penale;

    private String motivoRifiuto;

    private LocalDateTime dataCreazione;

    private long idCliente;

    private String nomeCliente;

    private long idCamera;

    private LocalDateTime dataConferma;

    private LocalDateTime dataAnnullamento;

    private String annullataDa;

    private String nota;

    /**
     * @return
     */
    public BigDecimal calcolaPenale() {
        // TODO implement here
        return null;
    }

    /**
     * @return
     */
    public BigDecimal calcolaTotale() {
        // TODO implement here
        return null;
    }

    /**
     * @param checkIn
     * @param checkOut
     * @return
     */
    public boolean verificaSovrapposizione(LocalDate checkIn, LocalDate checkOut) {
        // TODO implement here
        return false;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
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

    public StatoPrenotazione getStato() {
        return stato;
    }

    public void setStato(StatoPrenotazione stato) {
        this.stato = stato;
    }

    public BigDecimal getPrezzoCameraTotale() {
        return prezzoCameraTotale;
    }

    public void setPrezzoCameraTotale(BigDecimal prezzoCameraTotale) {
        this.prezzoCameraTotale = prezzoCameraTotale;
    }

    public BigDecimal getPenale() {
        return penale;
    }

    public void setPenale(BigDecimal penale) {
        this.penale = penale;
    }

    public String getMotivoRifiuto() {
        return motivoRifiuto;
    }

    public void setMotivoRifiuto(String motivoRifiuto) {
        this.motivoRifiuto = motivoRifiuto;
    }

    public LocalDateTime getDataCreazione() {
        return dataCreazione;
    }

    public void setDataCreazione(LocalDateTime dataCreazione) {
        this.dataCreazione = dataCreazione;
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

    public long getIdCamera() {
        return idCamera;
    }

    public void setIdCamera(long idCamera) {
        this.idCamera = idCamera;
    }

    public LocalDateTime getDataConferma() {
        return dataConferma;
    }

    public void setDataConferma(LocalDateTime dataConferma) {
        this.dataConferma = dataConferma;
    }

    public LocalDateTime getDataAnnullamento() {
        return dataAnnullamento;
    }

    public void setDataAnnullamento(LocalDateTime dataAnnullamento) {
        this.dataAnnullamento = dataAnnullamento;
    }

    public String getAnnullataDa() {
        return annullataDa;
    }

    public void setAnnullataDa(String annullataDa) {
        this.annullataDa = annullataDa;
    }

    public String getNota() {
        return nota;
    }

    public void setNota(String nota) {
        this.nota = nota;
    }

    @Override
    public String toString() {
        return "Prenotazione " + id + " (" + stato + ")";
    }
}
