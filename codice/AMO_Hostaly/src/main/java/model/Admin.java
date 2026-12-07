package model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import enums.Ruolo;
import enums.StatoPrenotazione;

/**
 * Administrator of the hotel: manages rooms, seasons, services,
 * staff accounts and reports.
 */
public class Admin extends Utenti {

    /**
     * Default constructor
     */
    public Admin() {
        this.role = Ruolo.ADMIN;
    }

    /**
     * @param username
     * @param passwordHash
     * @param fullName
     * @param email
     */
    public Admin(String username, String passwordHash, String fullName, String email) {
        super(username, passwordHash, fullName, email);
        this.role = Ruolo.ADMIN;
    }

    /**
     * @param camera
     * @return
     */
    public Camera creaCamera(Camera camera) {
        // TODO implement here
        return null;
    }

    /**
     * @param camera
     * @param prezzoBase
     * @param desc
     * @return
     */
    public Camera modificaCamera(Camera camera, BigDecimal prezzoBase, String desc) {
        // TODO implement here
        return null;
    }

    /**
     * @param cameraId
     * @return
     */
    public boolean eliminaCamera(Long cameraId) {
        // TODO implement here
        return false;
    }

    /**
     * @param camera
     * @param inManutenzione
     */
    public void impostaManutenzione(Camera camera, boolean inManutenzione) {
        // TODO implement here
    }

    /**
     * @param stagione
     * @return
     */
    public Stagione gestisciStagione(Stagione stagione) {
        // TODO implement here
        return null;
    }

    /**
     * @param servizio
     * @return
     */
    public ServizioExtra gestisciServizio(ServizioExtra servizio) {
        // TODO implement here
        return null;
    }

    /**
     * @param servizio
     * @param attivo
     */
    public void attivaDisattivaServizio(ServizioExtra servizio, boolean attivo) {
        // TODO implement here
    }

    /**
     * @param utente
     * @return
     */
    public Utenti creaAccountStaff(Utenti utente) {
        // TODO implement here
        return null;
    }

    /**
     * @param utente
     * @param attivo
     */
    public void abilitaDisabilitaUtente(Utenti utente, boolean attivo) {
        // TODO implement here
    }

    /**
     * @return
     */
    public List<Utenti> consultaClienti() {
        // TODO implement here
        return null;
    }

    /**
     * @param inizio
     * @param fine
     * @return
     */
    public double reportTassoOccupazione(LocalDate inizio, LocalDate fine) {
        // TODO implement here
        return 0.0d;
    }

    /**
     * @param inizio
     * @param fine
     * @return
     */
    public BigDecimal reportRicaviPeriodo(LocalDate inizio, LocalDate fine) {
        // TODO implement here
        return null;
    }

    /**
     * @return
     */
    public BigDecimal reportImportiDaIncassare() {
        // TODO implement here
        return null;
    }

    /**
     * @param anno
     * @return
     */
    public Map<String, BigDecimal> reportRicaviMensili(int anno) {
        // TODO implement here
        return null;
    }

    /**
     * @return
     */
    public Map<StatoPrenotazione, Long> reportDistribuzioneStati() {
        // TODO implement here
        return null;
    }
}
