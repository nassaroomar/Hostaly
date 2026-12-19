package app;

import org.springframework.stereotype.Component;

import database.DatabaseManager;
import database.PopolaDatabase;
import jakarta.annotation.PostConstruct;

/**
 * Prepares the local SQLite database at startup: the schema is created when
 * missing and the demo data is inserted only on an empty database (FR-32).
 */
@Component
public class DatabaseInitializer {

    @PostConstruct
    public void initialize() {
        DatabaseManager.createSchema();
        PopolaDatabase.populateIfEmpty();
    }
}
