package dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import database.DatabaseConnection;
import database.DatabaseException;
import enums.StatoCamera;
import enums.TipologiaCamera;
import model.Camera;

public final class RoomDao {

    private static final RoomDao INSTANCE = new RoomDao();

    private RoomDao() {
    }

    public static RoomDao getInstance() {
        return INSTANCE;
    }

    public long insert(Camera camera) {
        String sql = "INSERT INTO rooms (number, floor, type, base_price, max_guests, status, note) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, camera.getNumero());
            statement.setInt(2, camera.getPiano());
            statement.setString(3, camera.getTipologia().name());
            statement.setString(4, camera.getPrezzoBase().toPlainString());
            statement.setInt(5, camera.getMaxOspiti());
            statement.setString(6, camera.getStato().name());
            statement.setString(7, camera.getNota());
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                long id = keys.getLong(1);
                camera.setId(id);
                return id;
            }
        } catch (SQLException e) {
            throw new DatabaseException("Inserimento camera fallito", e);
        }
    }

    public Optional<Camera> findById(long id) {
        try (PreparedStatement statement = connection().prepareStatement("SELECT * FROM rooms WHERE id = ?")) {
            statement.setLong(1, id);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseException("Ricerca camera fallita", e);
        }
    }

    public Optional<Camera> findByNumber(String number) {
        try (PreparedStatement statement = connection().prepareStatement("SELECT * FROM rooms WHERE number = ?")) {
            statement.setString(1, number);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseException("Ricerca camera per numero fallita", e);
        }
    }

    public List<Camera> findAll() {
        List<Camera> rooms = new ArrayList<>();
        try (PreparedStatement statement = connection().prepareStatement("SELECT * FROM rooms ORDER BY number");
             ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                rooms.add(map(rs));
            }
            return rooms;
        } catch (SQLException e) {
            throw new DatabaseException("Lettura camere fallita", e);
        }
    }

    public void update(Camera camera) {
        String sql = "UPDATE rooms SET number = ?, floor = ?, type = ?, base_price = ?, max_guests = ?, status = ?, note = ? WHERE id = ?";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setString(1, camera.getNumero());
            statement.setInt(2, camera.getPiano());
            statement.setString(3, camera.getTipologia().name());
            statement.setString(4, camera.getPrezzoBase().toPlainString());
            statement.setInt(5, camera.getMaxOspiti());
            statement.setString(6, camera.getStato().name());
            statement.setString(7, camera.getNota());
            statement.setLong(8, camera.getId());
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Aggiornamento camera fallito", e);
        }
    }

    public boolean delete(long id) {
        try (PreparedStatement statement = connection().prepareStatement("DELETE FROM rooms WHERE id = ?")) {
            statement.setLong(1, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseException("Eliminazione camera fallita", e);
        }
    }

    private Camera map(ResultSet rs) throws SQLException {
        Camera camera = new Camera(
                rs.getString("number"),
                rs.getInt("floor"),
                TipologiaCamera.valueOf(rs.getString("type")),
                new BigDecimal(rs.getString("base_price")),
                rs.getInt("max_guests"),
                StatoCamera.valueOf(rs.getString("status")),
                rs.getString("note"));
        camera.setId(rs.getLong("id"));
        return camera;
    }

    private Connection connection() {
        return DatabaseConnection.getInstance().getConnection();
    }
}
