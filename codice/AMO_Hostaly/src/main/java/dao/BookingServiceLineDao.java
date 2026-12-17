package dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import database.DatabaseConnection;
import database.DatabaseException;
import enums.CategoriaServizio;
import model.PrenotazioneServizio;

/**
 * Persistence of the extra service lines charged to a booking
 * (table booking_service_lines).
 */
public final class BookingServiceLineDao {

    private static final BookingServiceLineDao INSTANCE = new BookingServiceLineDao();

    private BookingServiceLineDao() {
    }

    public static BookingServiceLineDao getInstance() {
        return INSTANCE;
    }

    public long insert(PrenotazioneServizio line) {
        String sql = "INSERT INTO booking_service_lines (booking_id, service_id, service_name, category, "
                + "unit_price_snapshot, quantity, service_date, added_by) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, line.getIdPrenotazione());
            statement.setLong(2, line.getIdServizio());
            statement.setString(3, line.getNomeServizio());
            statement.setString(4, line.getCategoria().name());
            statement.setString(5, line.getPrezzoUnitarioSnapshot().toPlainString());
            statement.setInt(6, line.getQuantita());
            statement.setString(7, line.getDataServizio().toString());
            statement.setString(8, line.getAggiuntoDa());
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                long id = keys.getLong(1);
                line.setId(id);
                return id;
            }
        } catch (SQLException e) {
            throw new DatabaseException("Inserimento servizio extra fallito", e);
        }
    }

    public List<PrenotazioneServizio> findByBookingId(long bookingId) {
        String sql = "SELECT * FROM booking_service_lines WHERE booking_id = ? ORDER BY id";
        List<PrenotazioneServizio> lines = new ArrayList<>();
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setLong(1, bookingId);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    lines.add(map(rs));
                }
            }
            return lines;
        } catch (SQLException e) {
            throw new DatabaseException("Lettura servizi extra della prenotazione fallita", e);
        }
    }

    public Optional<PrenotazioneServizio> findById(long id) {
        try (PreparedStatement statement = connection()
                .prepareStatement("SELECT * FROM booking_service_lines WHERE id = ?")) {
            statement.setLong(1, id);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseException("Ricerca servizio extra fallita", e);
        }
    }

    public boolean delete(long id) {
        try (PreparedStatement statement = connection()
                .prepareStatement("DELETE FROM booking_service_lines WHERE id = ?")) {
            statement.setLong(1, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseException("Eliminazione servizio extra fallita", e);
        }
    }

    private PrenotazioneServizio map(ResultSet rs) throws SQLException {
        PrenotazioneServizio line = new PrenotazioneServizio();
        line.setId(rs.getLong("id"));
        line.setIdPrenotazione(rs.getLong("booking_id"));
        line.setIdServizio(rs.getLong("service_id"));
        line.setNomeServizio(rs.getString("service_name"));
        line.setCategoria(CategoriaServizio.valueOf(rs.getString("category")));
        line.setPrezzoUnitarioSnapshot(new BigDecimal(rs.getString("unit_price_snapshot")));
        line.setQuantita(rs.getInt("quantity"));
        line.setDataServizio(LocalDate.parse(rs.getString("service_date")));
        line.setAggiuntoDa(rs.getString("added_by"));
        return line;
    }

    private Connection connection() {
        return DatabaseConnection.getInstance().getConnection();
    }
}
