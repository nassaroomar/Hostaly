package service;

import java.util.Map;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import enums.Ruolo;
import model.Utenti;

/**
 * Role based route protection (FR-04): every protected route declares the
 * role it requires; unauthenticated users are blocked and sent to the login
 * page, authenticated users navigating to a route of another role are blocked
 * and sent to the home route of their own role.
 */
public final class AccessControl {

    /** Login page, always reachable. */
    public static final String LOGIN_ROUTE = "/";

    private static final Logger LOGGER = LogManager.getLogger(AccessControl.class);

    /** Route -> required role (FR-01 redirects, FR-04 blocking). */
    private static final Map<String, Ruolo> PROTECTED_ROUTES = Map.of(
            "/admin", Ruolo.ADMIN,
            "/gestore", Ruolo.GESTORE,
            "/client", Ruolo.CLIENTE);

    /** Home route of each role. */
    public static String homeRoute(Ruolo role) {
        return switch (role) {
            case ADMIN -> "/admin";
            case GESTORE -> "/gestore";
            case CLIENTE -> "/client";
        };
    }

    /** The role required by the route, or null when the route is public. */
    public static Ruolo requiredRole(String route) {
        return PROTECTED_ROUTES.get(route);
    }

    /**
     * Checks a navigation attempt (FR-04).
     *
     * @return true when the user may see the route; public routes are always
     *         allowed, protected routes need a valid session of the right role
     */
    public boolean canAccess(Sessione session, String route) {
        Ruolo required = requiredRole(route);
        if (required == null) {
            // public route (login page or unknown route)
            return true;
        }
        Utenti user = activeUser(session);
        if (user == null) {
            LOGGER.warn("event=ROUTE_BLOCKED route={} reason=unauthenticated", route);
            return false;
        }
        if (user.getRole() != required) {
            LOGGER.warn("event=ROUTE_BLOCKED route={} reason=wrong_role user={} role={}",
                    route, user.getUsername(), user.getRole());
            return false;
        }
        return true;
    }

    /**
     * Destination of a blocked navigation (FR-04): null when access is
     * granted, the login page when not authenticated, otherwise the home
     * route of the user's own role.
     */
    public String redirectFor(Sessione session, String route) {
        if (canAccess(session, route)) {
            return null;
        }
        Utenti user = activeUser(session);
        if (user == null) {
            return LOGIN_ROUTE;
        }
        return homeRoute(user.getRole());
    }

    /** The authenticated, active user behind the session, or null. */
    public Utenti currentUser(Sessione session) {
        return activeUser(session);
    }

    /** Requires a valid session of an active user. */
    public Utenti requireAuthenticated(Sessione session) {
        Utenti user = activeUser(session);
        if (user == null) {
            throw new AuthorizationException("Operazione consentita solo a un utente autenticato");
        }
        return user;
    }

    /** Requires the user to hold one of the given roles. */
    public Utenti requireRole(Sessione session, Ruolo... roles) {
        Utenti user = requireAuthenticated(session);
        for (Ruolo role : roles) {
            if (user.getRole() == role) {
                return user;
            }
        }
        throw new AuthorizationException(
                "Ruolo non sufficiente per l'operazione richiesta: " + user.getRole());
    }

    /** Requires the ADMIN role (FR-05). */
    public Utenti requireAdmin(Sessione session) {
        return requireRole(session, Ruolo.ADMIN);
    }

    /** Session must be valid (not logged out / expired) and user active. */
    private Utenti activeUser(Sessione session) {
        if (session == null || !session.isValid()) {
            return null;
        }
        Utenti user = session.getUser();
        return user != null && user.isActive() ? user : null;
    }
}
