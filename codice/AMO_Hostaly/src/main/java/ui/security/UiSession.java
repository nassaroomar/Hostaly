package ui.security;

import java.util.Optional;

import com.vaadin.flow.server.VaadinSession;

import service.AuthorizationException;
import service.Sessione;

/**
 * Stores the authenticated Sessione in the VaadinSession, so every view of
 * the same browser session sees the same backend session (FR-03).
 */
public final class UiSession {

    public static final String ATTRIBUTE_NAME = "hostaly.sessione";

    private UiSession() {
    }

    public static Optional<Sessione> current() {
        VaadinSession session = VaadinSession.getCurrent();
        if (session == null) {
            return Optional.empty();
        }
        Object value = session.getAttribute(ATTRIBUTE_NAME);
        return value instanceof Sessione sessione ? Optional.of(sessione) : Optional.empty();
    }

    public static Sessione requireCurrent() {
        return current().orElseThrow(
                () -> new AuthorizationException("Sessione non disponibile: effettuare di nuovo il login"));
    }

    public static void set(Sessione session) {
        VaadinSession vaadinSession = VaadinSession.getCurrent();
        if (vaadinSession == null) {
            throw new IllegalStateException("Nessuna sessione Vaadin attiva");
        }
        vaadinSession.setAttribute(ATTRIBUTE_NAME, session);
    }

    public static void clear() {
        VaadinSession session = VaadinSession.getCurrent();
        if (session != null) {
            session.setAttribute(ATTRIBUTE_NAME, null);
        }
    }
}
