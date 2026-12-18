package service;

import java.math.BigDecimal;
import java.util.List;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import dao.ServiceDao;
import enums.CategoriaServizio;
import model.ServizioExtra;
import model.Utenti;

/**
 * Catalogue of the extra services (SRS FR-28): the ADMIN creates and
 * updates the services and activates or suspends them. A suspended service
 * cannot be added to new bookings but remains valid on the historical
 * snapshots already stored.
 */
public class ServiceCatalogService {

    private static final Logger LOGGER = LogManager.getLogger(ServiceCatalogService.class);

    private final ServiceDao services = ServiceDao.getInstance();

    private final AccessControl access;

    public ServiceCatalogService() {
        this(new AccessControl());
    }

    public ServiceCatalogService(AccessControl access) {
        if (access == null) {
            throw new ValidationException("Controllo accessi non valido");
        }
        this.access = access;
    }

    // ------------------------------------------------------------------
    // Consultation
    // ------------------------------------------------------------------

    public List<ServizioExtra> findAll() {
        return services.findAll();
    }

    /** Services currently selectable for new bookings. */
    public List<ServizioExtra> findActive() {
        return services.findAll().stream().filter(ServizioExtra::isAttivo).toList();
    }

    public ServizioExtra get(long serviceId) {
        return services.findById(serviceId)
                .orElseThrow(() -> new ValidationException("Servizio inesistente con id=" + serviceId));
    }

    // ------------------------------------------------------------------
    // Catalogue management (FR-28)
    // ------------------------------------------------------------------

    /** Creates a service (FR-28): ADMIN only. New services are active. */
    public ServizioExtra add(Sessione session, String nome, CategoriaServizio categoria,
                             BigDecimal prezzo, String descrizione) {
        Utenti actor = access.requireAdmin(session);
        validate(nome, categoria, prezzo);
        ServizioExtra service = new ServizioExtra(nome.trim(), categoria, prezzo, descrizione);
        services.insert(service);
        LOGGER.info("event=SERVICE_ADDED serviceId={} name={} category={} price={} user={}",
                service.getId(), service.getNome(), categoria, prezzo, actor.getUsername());
        return service;
    }

    /** Updates name, category, price and description (FR-28): ADMIN only. */
    public ServizioExtra update(Sessione session, long serviceId, String nome, CategoriaServizio categoria,
                                BigDecimal prezzo, String descrizione) {
        Utenti actor = access.requireAdmin(session);
        validate(nome, categoria, prezzo);
        ServizioExtra service = get(serviceId);
        service.setNome(nome.trim());
        service.setCategoria(categoria);
        service.setPrezzo(prezzo);
        service.setDescrizione(descrizione);
        services.update(service);
        LOGGER.info("event=SERVICE_UPDATED serviceId={} name={} category={} price={} user={}",
                serviceId, service.getNome(), categoria, prezzo, actor.getUsername());
        return service;
    }

    /** Activates or suspends a service (FR-28): ADMIN only. */
    public ServizioExtra setActive(Sessione session, long serviceId, boolean attivo) {
        Utenti actor = access.requireAdmin(session);
        ServizioExtra service = get(serviceId);
        service.setAttivo(attivo);
        services.update(service);
        LOGGER.info("event=SERVICE_STATE_CHANGED serviceId={} active={} user={}",
                serviceId, attivo, actor.getUsername());
        return service;
    }

    private void validate(String nome, CategoriaServizio categoria, BigDecimal prezzo) {
        if (nome == null || nome.isBlank()) {
            throw new ValidationException("Il nome del servizio e' obbligatorio");
        }
        if (categoria == null) {
            throw new ValidationException("La categoria del servizio e' obbligatoria");
        }
        if (prezzo == null || prezzo.signum() <= 0) {
            throw new ValidationException("Il prezzo del servizio deve essere maggiore di zero");
        }
    }
}
