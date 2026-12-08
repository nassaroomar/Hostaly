package model;

/**
 * Observer of booking state changes.
 */
public interface PrenotazioneObserver {

    /**
     * @param prenotazione
     */
    public void update(Prenotazione prenotazione);
}
