package model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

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
     * Penalty currently applied to the booking (0.00 when none).
     *
     * @return
     */
    public BigDecimal calcolaPenale() {
        return penale == null ? BigDecimal.ZERO : penale;
    }

    /**
     * Total owed for the booking: stay amount plus penalty.
     *
     * @return
     */
    public BigDecimal calcolaTotale() {
        BigDecimal soggiorno = prezzoCameraTotale == null ? BigDecimal.ZERO : prezzoCameraTotale;
        return soggiorno.add(calcolaPenale());
    }

    /**
     * True when the stay [checkIn, checkOut) of this booking overlaps the
     * given interval (rules R2 / R3).
     *
     * @param checkIn
     * @param checkOut
     * @return
     */
    public boolean verificaSovrapposizione(LocalDate checkIn, LocalDate checkOut) {
        if (this.checkIn == null || this.checkOut == null || checkIn == null || checkOut == null) {
            return false;
        }
        return this.checkIn.isBefore(checkOut) && this.checkOut.isAfter(checkIn);
    }

    /**
     * Number of nights of the stay (0 when dates are missing or inverted).
     *
     * @return
     */
    public int getNotti() {
        if (checkIn == null || checkOut == null) {
            return 0;
        }
        long notti = ChronoUnit.DAYS.between(checkIn, checkOut);
        return notti > 0 ? (int) notti : 0;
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
