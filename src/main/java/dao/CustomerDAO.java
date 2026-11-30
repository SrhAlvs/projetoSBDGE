package dao;

import config.ConnectionFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/*
* Gerencia o cadastro de clientes respeitando exatamente as colunas do schema.sql
* */
public class CustomerDAO {

    public record CustomerRow(
            int idCustomer,
            String name,
            String cpfCnpj,
            String email,
            Timestamp createdAt
    ) {}

    public List<CustomerRow> listAll() throws SQLException {
        String sql = "SELECT id_customer, name, cpf_cnpj, email, created_at FROM customer ORDER BY id_customer";
        List<CustomerRow> list = new ArrayList<>();

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                list.add(mapRow(rs));
            }
        }
        return list;
    }

    public CustomerRow findById(int idCustomer) throws SQLException {
        String sql = "SELECT id_customer, name, cpf_cnpj, email, created_at FROM customer WHERE id_customer = ?";

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, idCustomer);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    public int insert(String name, String cpfCnpj, String email) throws SQLException {
        String sql = "INSERT INTO customer (name, cpf_cnpj, email) VALUES (?, ?, ?)";

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            stmt.setString(1, name);
            stmt.setString(2, cpfCnpj);
            if (email != null && !email.isBlank()) {
                stmt.setString(3, email);
            } else {
                stmt.setNull(3, Types.VARCHAR);
            }
            stmt.executeUpdate();

            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
        }
        throw new SQLException("Não foi possível obter o ID do cliente cadastrado.");
    }

    public void update(int idCustomer, String name, String cpfCnpj, String email) throws SQLException {
        String sql = "UPDATE customer SET name = ?, cpf_cnpj = ?, email = ? WHERE id_customer = ?";

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, name);
            stmt.setString(2, cpfCnpj);
            if (email != null && !email.isBlank()) {
                stmt.setString(3, email);
            } else {
                stmt.setNull(3, Types.VARCHAR);
            }
            stmt.setInt(4, idCustomer);
            stmt.executeUpdate();
        }
    }

    public void delete(int idCustomer) throws SQLException {
        String sql = "DELETE FROM customer WHERE id_customer = ?";

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, idCustomer);
            stmt.executeUpdate();
        }
    }

    private CustomerRow mapRow(ResultSet rs) throws SQLException {
        return new CustomerRow(
                rs.getInt("id_customer"),
                rs.getString("name"),
                rs.getString("cpf_cnpj"),
                rs.getString("email"),
                rs.getTimestamp("created_at")
        );
    }
}