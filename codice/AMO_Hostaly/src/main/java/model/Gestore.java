package model;

import java.time.LocalDate;
import java.util.List;

import enums.Ruolo;

/**
 * Reception manager: handles bookings, check in / check out,
 * extra services and payments.
 */
public class Gestore extends Utenti {

    /**
     * Default constructor
     */
    public Gestore() {
        this.role = Ruolo.GESTORE;
    }

    /**
     * @param username
     * @param passwordHash
     * @param fullName
     * @param email
     */
    public Gestore(String username, String passwordHash, String fullName, String email) {
        super(username, passwordHash, fullName, email);
        this.role = Ruolo.GESTORE;
    }

    /**
     * @param prenotazione
     */
    public void confermaPrenotazione(Prenotazione prenotazione) {
        // TODO implement here
    }

    /**
     * @param prenotazione
     * @param motivo
     */
    public void rifiutaPrenotazione(Prenotazione prenotazione, String motivo) {
        // TODO implement here
    }

    /**
     * @param cliente
     * @param camera
     * @param checkIn
     * @param checkOut
     * @return
     */
    public Prenotazione creaWalkIn(Cliente cliente, Camera camera, LocalDate checkIn, LocalDate checkOut) {
        // TODO implement here
        return null;
    }

    /**
     * @param prenotazione
     */
    public void eseguiCheckIn(Prenotazione prenotazione) {
        // TODO implement here
    }

    /**
     * @param prenotazione
     * @return
     */
    public Fattura eseguiCheckOut(Prenotazione prenotazione) {
        // TODO implement here
        return null;
    }

    /**
     * @param prenotazione
     * @param servizio
     * @param qta
     * @return
     */
    public PrenotazioneServizio aggiungiServizioExtra(Prenotazione prenotazione, ServizioExtra servizio, int qta) {
        // TODO implement here
        return null;
    }

    /**
     * @param prenotazione
     * @param riga
     */
    public void rimuoviServizioExtra(Prenotazione prenotazione, PrenotazioneServizio riga) {
        // TODO implement here
    }

    /**
     * @param fattura
     * @param gateway
     */
    public void registraIncasso(Fattura fattura, PaymentGateway gateway) {
        // TODO implement here
    }

    /**
     * @return
     */
    public List<Camera> monitoraDashboardCamere() {
        // TODO implement here
        return null;
    }

    /**
     * @param camera
     */
    public void segnaCameraDisponibile(Camera camera) {
        // TODO implement here
    }
}
