package model;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import enums.StatoPrenotazione;

/**
 * Observer that notifies the client when the related booking changes
 * (SRS FR-18): the message produced for the latest state is kept in memory
 * for the user interface and every update is written to the business log as
 * {@code event=BOOKING_CLIENT_NOTIFIED}.
 */
public class NotificaClienteObserver implements PrenotazioneObserver {

    private static final Logger LOGGER = LogManager.getLogger(NotificaClienteObserver.class);

    private final List<String> notifiche = new CopyOnWriteArrayList<>();

    /**
     * Builds the message for the current state of the booking and records it.
     *
     * @param prenotazione
     */
    @Override
    public void update(Prenotazione prenotazione) {
        if (prenotazione == null) {
            return;
        }
        String message = messaggio(prenotazione);
        notifiche.add(message);
        LOGGER.info("event=BOOKING_CLIENT_NOTIFIED bookingId={} roomId={} guest={} status={}",
                prenotazione.getId(), prenotazione.getIdCamera(), prenotazione.getNomeCliente(),
                prenotazione.getStato());
    }

    /** Message shown to the client for the current booking state. */
    private static String messaggio(Prenotazione prenotazione) {
        String base = "Prenotazione " + prenotazione.getId() + " (camera "
                + prenotazione.getIdCamera() + "): ";
        StatoTesto stato = prenotazione.getStato() == null ? null : StatoTesto.of(prenotazione.getStato());
        if (stato == null) {
            return base + "aggiornamento disponibile";
        }
        String message = base + stato.testo;
        if (prenotazione.getMotivoRifiuto() != null && !prenotazione.getMotivoRifiuto().isBlank()) {
            message += " - " + prenotazione.getMotivoRifiuto();
        }
        return message;
    }

    /** Every message produced so far, in chronological order. */
    public List<String> getNotifiche() {
        return List.copyOf(notifiche);
    }

    /** Latest message produced, or null when nothing was notified yet. */
    public String getUltimaNotifica() {
        return notifiche.isEmpty() ? null : notifiche.get(notifiche.size() - 1);
    }

    /** Number of notifications produced so far. */
    public int getConteggioNotifiche() {
        return notifiche.size();
    }

    /** Drops every recorded notification. */
    public void azzerra() {
        notifiche.clear();
    }

    /** User facing text of each booking state. */
    private enum StatoTesto {
        PENDING("richiesta ricevuta, in attesa di conferma"),
        CONFIRMED("confermata"),
        CHECKED_IN("in corso"),
        CHECKED_OUT("terminata"),
        CANCELLED("annullata"),
        REJECTED("respinta");

        private final String testo;

        StatoTesto(String testo) {
            this.testo = testo;
        }

        static StatoTesto of(StatoPrenotazione stato) {
            return valueOf(stato.name());
        }
    }
}
