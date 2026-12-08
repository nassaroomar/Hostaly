package model;

import java.math.BigDecimal;
import java.time.LocalDate;

import enums.StatoCamera;
import enums.TipologiaCamera;

/**
 * Hotel room. Generated from the class diagram and completed with
 * the fields that existed in the previous Room model.
 */
public class Camera implements AggiornaStatoCameraObserver {

    /**
     * Default constructor
     */
    public Camera() {
    }

    /**
     * @param numero
     * @param piano
     * @param tipologia
     * @param prezzoBase
     * @param maxOspiti
     * @param stato
     * @param nota
     */
    public Camera(String numero, int piano, TipologiaCamera tipologia, BigDecimal prezzoBase,
                  int maxOspiti, StatoCamera stato, String nota) {
        this.numero = numero;
        this.piano = piano;
        this.tipologia = tipologia;
        this.prezzoBase = prezzoBase;
        this.maxOspiti = maxOspiti;
        this.stato = stato;
        this.nota = nota;
    }

    private long id;

    private String numero;

    private TipologiaCamera tipologia;

    private BigDecimal prezzoBase;

    private String descrizione;

    private StatoCamera stato;

    private int piano;

    private int maxOspiti;

    private String nota;

    /**
     * @param checkIn
     * @param checkOut
     * @return
     */
    public boolean isDisponibile(LocalDate checkIn, LocalDate checkOut) {
        // TODO implement here
        return false;
    }

    /**
     * @return
     */
    public boolean haPrenotazioni() {
        // TODO implement here
        return false;
    }

    /**
     * @param prenotazione
     */
    @Override
    public void update(Prenotazione prenotazione) {
        // TODO implement here
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getNumero() {
        return numero;
    }

    public void setNumero(String numero) {
        this.numero = numero;
    }

    public TipologiaCamera getTipologia() {
        return tipologia;
    }

    public void setTipologia(TipologiaCamera tipologia) {
        this.tipologia = tipologia;
    }

    public BigDecimal getPrezzoBase() {
        return prezzoBase;
    }

    public void setPrezzoBase(BigDecimal prezzoBase) {
        this.prezzoBase = prezzoBase;
    }

    public String getDescrizione() {
        return descrizione;
    }

    public void setDescrizione(String descrizione) {
        this.descrizione = descrizione;
    }

    public StatoCamera getStato() {
        return stato;
    }

    public void setStato(StatoCamera stato) {
        this.stato = stato;
    }

    public int getPiano() {
        return piano;
    }

    public void setPiano(int piano) {
        this.piano = piano;
    }

    public int getMaxOspiti() {
        return maxOspiti;
    }

    public void setMaxOspiti(int maxOspiti) {
        this.maxOspiti = maxOspiti;
    }

    public String getNota() {
        return nota;
    }

    public void setNota(String nota) {
        this.nota = nota;
    }

    @Override
    public String toString() {
        return "Camera " + numero + " (" + tipologia + ")";
    }
}
