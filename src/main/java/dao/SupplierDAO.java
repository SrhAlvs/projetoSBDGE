package dao;

import config.ConnectionFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/*
* Cobre todas as colunas de supplier.
* */
public class SupplierDAO {

    public record SupplierRow(
            int idSupplier,
            String companyName,
            String tradeName,
            String cnpj,
            String email,
            boolean active
    ) {}

    public List<SupplierRow> listAll() throws SQLException {
        String sql = "SELECT id_supplier, company_name, trade_name, cnpj, email, is_active FROM supplier ORDER BY id_supplier";
        List<SupplierRow> list = new ArrayList<>();

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                list.add(mapRow(rs));
            }
        }
        return list;
    }

    public SupplierRow findById(int idSupplier) throws SQLException {
        String sql = "SELECT id_supplier, company_name, trade_name, cnpj, email, is_active FROM supplier WHERE id_supplier = ?";

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, idSupplier);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    public int insert(String companyName, String tradeName, String cnpj, String email) throws SQLException {
        String sql = "INSERT INTO supplier (company_name, trade_name, cnpj, email) VALUES (?, ?, ?, ?)";

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            stmt.setString(1, companyName);
            setOptionalString(stmt, 2, tradeName);
            stmt.setString(3, cnpj);
            setOptionalString(stmt, 4, email);
            stmt.executeUpdate();

            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
        }
        throw new SQLException("Não foi possível obter o ID do fornecedor cadastrado.");
    }

    public void update(int idSupplier, String companyName, String tradeName, String cnpj, String email) throws SQLException {
        String sql = "UPDATE supplier SET company_name = ?, trade_name = ?, cnpj = ?, email = ? WHERE id_supplier = ?";

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, companyName);
            setOptionalString(stmt, 2, tradeName);
            stmt.setString(3, cnpj);
            setOptionalString(stmt, 4, email);
            stmt.setInt(5, idSupplier);
            stmt.executeUpdate();
        }
    }

    public void setActive(int idSupplier, boolean active) throws SQLException {
        String sql = "UPDATE supplier SET is_active = ? WHERE id_supplier = ?";

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setBoolean(1, active);
            stmt.setInt(2, idSupplier);
            stmt.executeUpdate();
        }
    }

    public void delete(int idSupplier) throws SQLException {
        String sql = "DELETE FROM supplier WHERE id_supplier = ?";

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, idSupplier);
            stmt.executeUpdate();
        }
    }

    private void setOptionalString(PreparedStatement stmt, int index, String value) throws SQLException {
        if (value != null && !value.isBlank()) {
            stmt.setString(index, value);
        } else {
            stmt.setNull(index, Types.VARCHAR);
        }
    }

    private SupplierRow mapRow(ResultSet rs) throws SQLException {
        return new SupplierRow(
                rs.getInt("id_supplier"),
                rs.getString("company_name"),
                rs.getString("trade_name"),
                rs.getString("cnpj"),
                rs.getString("email"),
                rs.getBoolean("is_active")
        );
    }
}