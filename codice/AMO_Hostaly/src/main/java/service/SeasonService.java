package service;

import java.time.LocalDate;
import java.util.List;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import dao.SeasonDao;
import model.Stagione;
import model.Utenti;

/**
 * Management of the seasonal pricing periods (SRS FR-11): the ADMIN creates,
 * updates and deletes the seasons, each one with a name, a date window and a
 * price multiplier applied by {@link PricingService}.
 */
public class SeasonService {

    private static final Logger LOGGER = LogManager.getLogger(SeasonService.class);

    private final SeasonDao seasons = SeasonDao.getInstance();

    private final AccessControl access;

    public SeasonService() {
        this(new AccessControl());
    }

    public SeasonService(AccessControl access) {
        if (access == null) {
            throw new ValidationException("Controllo accessi non valido");
        }
        this.access = access;
    }

    // ------------------------------------------------------------------
    // Consultation
    // ------------------------------------------------------------------

    public List<Stagione> findAll() {
        return seasons.findAll();
    }

    public Stagione get(long seasonId) {
        return seasons.findById(seasonId)
                .orElseThrow(() -> new ValidationException("Stagione inesistente con id=" + seasonId));
    }

    // ------------------------------------------------------------------
    // Management (FR-11, ADMIN only)
    // ------------------------------------------------------------------

    /** Creates a seasonal period: ADMIN only. */
    public Stagione add(Sessione session, String nome, LocalDate dataInizio, LocalDate dataFine,
                         double moltiplicatore) {
        Utenti actor = access.requireAdmin(session);
        validate(nome, dataInizio, dataFine, moltiplicatore);
        Stagione season = new Stagione(nome.trim(), dataInizio, dataFine, moltiplicatore);
        seasons.insert(season);
        LOGGER.info("event=SEASON_ADDED seasonId={} name={} start={} end={} factor={} user={}",
                season.getId(), season.getNome(), dataInizio, dataFine, moltiplicatore, actor.getUsername());
        return season;
    }

    /** Updates a seasonal period: ADMIN only. */
    public Stagione update(Sessione session, long seasonId, String nome, LocalDate dataInizio,
                            LocalDate dataFine, double moltiplicatore) {
        Utenti actor = access.requireAdmin(session);
        validate(nome, dataInizio, dataFine, moltiplicatore);
        Stagione season = get(seasonId);
        season.setNome(nome.trim());
        season.setDataInizio(dataInizio);
        season.setDataFine(dataFine);
        season.setMoltiplicatore(moltiplicatore);
        seasons.update(season);
        LOGGER.info("event=SEASON_UPDATED seasonId={} name={} start={} end={} factor={} user={}",
                seasonId, season.getNome(), dataInizio, dataFine, moltiplicatore, actor.getUsername());
        return season;
    }

    /** Deletes a seasonal period: ADMIN only. */
    public void delete(Sessione session, long seasonId) {
        Utenti actor = access.requireAdmin(session);
        Stagione season = get(seasonId);
        seasons.delete(seasonId);
        LOGGER.info("event=SEASON_DELETED seasonId={} name={} user={}",
                seasonId, season.getNome(), actor.getUsername());
    }

    private void validate(String nome, LocalDate dataInizio, LocalDate dataFine, double moltiplicatore) {
        if (nome == null || nome.isBlank()) {
            throw new ValidationException("Il nome della stagione e' obbligatorio");
        }
        if (dataInizio == null || dataFine == null) {
            throw new ValidationException("Le date di inizio e fine stagione sono obbligatorie");
        }
        if (dataFine.isBefore(dataInizio)) {
            throw new ValidationException("La data di fine deve essere successiva o uguale alla data di inizio");
        }
        if (moltiplicatore <= 0) {
            throw new ValidationException("Il fattore stagionale deve essere maggiore di zero");
        }
    }
}
