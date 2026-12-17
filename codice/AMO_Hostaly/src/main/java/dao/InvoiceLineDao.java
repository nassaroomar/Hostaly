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

import database.DatabaseConnection;
import database.DatabaseException;
import model.RigaFattura;

public final class InvoiceLineDao {

    private static final InvoiceLineDao INSTANCE = new InvoiceLineDao();

    private InvoiceLineDao() {
    }

    public static InvoiceLineDao getInstance() {
        return INSTANCE;
    }

    public long insert(RigaFattura line) {
        String sql = "INSERT INTO invoice_lines (invoice_id, kind, description, quantity, unit_price, line_date) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, line.getIdFattura());
            statement.setString(2, line.getTipo());
            statement.setString(3, line.getDescrizione());
            statement.setInt(4, line.getQuantita());
            statement.setString(5, line.getPrezzoUnitario().toPlainString());
            statement.setString(6, line.getDataRiga() == null ? null : line.getDataRiga().toString());
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                long id = keys.getLong(1);
                line.setId(id);
                return id;
            }
        } catch (SQLException e) {
            throw new DatabaseException("Inserimento riga fattura fallito", e);
        }
    }

    public List<RigaFattura> findByInvoiceId(long invoiceId) {
        String sql = "SELECT * FROM invoice_lines WHERE invoice_id = ? ORDER BY id";
        List<RigaFattura> lines = new ArrayList<>();
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setLong(1, invoiceId);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    lines.add(map(rs));
                }
            }
            return lines;
        } catch (SQLException e) {
            throw new DatabaseException("Lettura righe fattura fallita", e);
        }
    }

    private RigaFattura map(ResultSet rs) throws SQLException {
        String date = rs.getString("line_date");
        RigaFattura line = new RigaFattura(
                rs.getString("kind"),
                rs.getString("description"),
                rs.getInt("quantity"),
                new BigDecimal(rs.getString("unit_price")),
                date == null ? null : LocalDate.parse(date));
        line.setId(rs.getLong("id"));
        line.setIdFattura(rs.getLong("invoice_id"));
        return line;
    }

    private Connection connection() {
        return DatabaseConnection.getInstance().getConnection();
    }
}
