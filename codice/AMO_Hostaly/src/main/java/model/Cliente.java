package model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import enums.Ruolo;
import enums.TipologiaCamera;

/**
 * Guest of the hotel: searches rooms, books, requests extra
 * services and views invoices.
 */
public class Cliente extends Utenti {

    /**
     * Default constructor
     */
    public Cliente() {
        this.role = Ruolo.CLIENTE;
    }

    /**
     * @param username
     * @param passwordHash
     * @param fullName
     * @param email
     */
    public Cliente(String username, String passwordHash, String fullName, String email) {
        super(username, passwordHash, fullName, email);
        this.role = Ruolo.CLIENTE;
    }

    /**
     * Session invalidation is handled by service.SessionManager (FR-03).
     */
    @Override
    public void logout() {
        super.logout();
    }

    /**
     * @param checkIn
     * @param checkOut
     * @param tipo
     * @return
     */
    public List<Camera> cercaCamere(LocalDate checkIn, LocalDate checkOut, TipologiaCamera tipo) {
        // TODO implement here
        return null;
    }

    /**
     * @param camera
     * @param checkIn
     * @param checkOut
     * @return
     */
    public BigDecimal calcolaPreventivo(Camera camera, LocalDate checkIn, LocalDate checkOut) {
        // TODO implement here
        return null;
    }

    /**
     * @param camera
     * @param checkIn
     * @param checkOut
     * @return
     */
    public Prenotazione inviaPrenotazione(Camera camera, LocalDate checkIn, LocalDate checkOut) {
        // TODO implement here
        return null;
    }

    /**
     * @param prenotazione
     * @param nuovoIn
     * @param nuovoOut
     * @return
     */
    public boolean modificaDate(Prenotazione prenotazione, LocalDate nuovoIn, LocalDate nuovoOut) {
        // TODO implement here
        return false;
    }

    /**
     * @param prenotazione
     */
    public void annullaPrenotazione(Prenotazione prenotazione) {
        // TODO implement here
    }

    /**
     * @param prenotazione
     * @param servizio
     * @param qta
     * @return
     */
    public PrenotazioneServizio richiediServizioExtra(Prenotazione prenotazione, ServizioExtra servizio, int qta) {
        // TODO implement here
        return null;
    }

    /**
     * @return
     */
    public List<Fattura> visualizzaFatture() {
        // TODO implement here
        return null;
    }

    /**
     * @param fatturaId
     * @return
     */
    public Fattura dettaglioFattura(Long fatturaId) {
        // TODO implement here
        return null;
    }
}
