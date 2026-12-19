package ui.security;

import java.util.Optional;

import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;

import enums.Ruolo;
import model.Utenti;
import service.AccessControl;
import service.AuthService;
import service.Sessione;

/**
 * Base class of every protected view (FR-04 / SEC-01): the server-side guard
 * runs before the view is opened and redirects unauthenticated users to the
 * login page and authenticated users to the home of their own role.
 */
public abstract class ProtectedView extends VerticalLayout implements BeforeEnterObserver {

    private final AuthService auth;

    protected ProtectedView(AuthService auth) {
        if (auth == null) {
            throw new IllegalArgumentException("AuthService obbligatorio");
        }
        this.auth = auth;
        setSizeFull();
        setPadding(true);
        setSpacing(true);
    }

    protected abstract Ruolo requiredRole();

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        Sessione stored = UiSession.current().orElse(null);
        Optional<Sessione> live = stored == null
                ? Optional.empty()
                : auth.sessions().find(stored.getToken());
        if (live.isEmpty()) {
            UiSession.clear();
            event.forwardTo(AccessControl.LOGIN_ROUTE);
            return;
        }
        String redirect = auth.access().redirectFor(live.get(), AccessControl.homeRoute(requiredRole()));
        if (redirect != null) {
            event.forwardTo(redirect);
        }
    }

    protected AuthService auth() {
        return auth;
    }

    protected Utenti currentUser() {
        return UiSession.requireCurrent().getUser();
    }
}
