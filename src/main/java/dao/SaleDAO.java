package dao;

import config.ConnectionFactory;

import java.math.BigDecimal;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/*
* Gerencia o cabeçalho da venda, os itens (sale_item), a consulta de saldo pago
* e as chamadas das 3 procedures (sp_register_payment, sp_finalize_sale e sp_cancel_sale).
* */
public class SaleDAO {

    public record CustomerBasic(int idCustomer, String name, String cpfCnpj) {}

    public record SaleFinancialStatus(
            int idSale,
            String status,
            int itemCount,
            BigDecimal totalAmount,
            BigDecimal totalPaid,
            BigDecimal remainingBalance
    ) {}

    public List<CustomerBasic> listCustomersBasic() throws SQLException {
        String sql = "SELECT id_customer, name, cpf_cnpj FROM customer ORDER BY id_customer";
        List<CustomerBasic> list = new ArrayList<>();

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                list.add(new CustomerBasic(
                        rs.getInt("id_customer"),
                        rs.getString("name"),
                        rs.getString("cpf_cnpj")
                ));
            }
        }
        return list;
    }

    public boolean customerExists(int customerId) throws SQLException {
        String sql = "SELECT 1 FROM customer WHERE id_customer = ?";
        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, customerId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    public Boolean findProductActiveStatus(int productId) throws SQLException {
        String sql = "SELECT is_active FROM product WHERE id_product = ?";
        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, productId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getBoolean("is_active") : null;
            }
        }
    }

    public int createSale(Integer customerId, int employeeId) throws SQLException {
        String sql = "INSERT INTO sale (customer_id, employee_id) VALUES (?, ?)";

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            if (customerId != null) {
                stmt.setInt(1, customerId);
            } else {
                stmt.setNull(1, Types.INTEGER);
            }
            stmt.setInt(2, employeeId);
            stmt.executeUpdate();

            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
        }
        throw new SQLException("Não foi possível obter o ID da venda criada.");
    }

    // Se customUnitPrice for null, a trigger trg_sale_item_set_price preenche com o preço atual do produto
    public void addSaleItem(int saleId, int productId, BigDecimal quantity, BigDecimal customUnitPrice) throws SQLException {
        String sql = "INSERT INTO sale_item (sale_id, product_id, quantity, unit_price) VALUES (?, ?, ?, ?)";

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, saleId);
            stmt.setInt(2, productId);
            stmt.setBigDecimal(3, quantity);
            if (customUnitPrice != null) {
                stmt.setBigDecimal(4, customUnitPrice);
            } else {
                stmt.setNull(4, Types.DECIMAL);
            }
            stmt.executeUpdate();
        }
    }

    public boolean removeSaleItem(int saleId, int saleItemId) throws SQLException {
        String sql = "DELETE FROM sale_item WHERE id_sale_item = ? AND sale_id = ?";

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, saleItemId);
            stmt.setInt(2, saleId);
            return stmt.executeUpdate() > 0;
        }
    }

    public SaleFinancialStatus getSaleFinancialStatus(int saleId) throws SQLException {
        String sql = """
                SELECT id_sale, status, item_count, total_amount, total_paid, remaining_balance
                FROM vw_sale_summary
                WHERE id_sale = ?
                """;

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, saleId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return new SaleFinancialStatus(
                            rs.getInt("id_sale"),
                            rs.getString("status"),
                            rs.getInt("item_count"),
                            rs.getBigDecimal("total_amount"),
                            rs.getBigDecimal("total_paid"),
                            rs.getBigDecimal("remaining_balance")
                    );
                }
            }
        }
        return null;
    }

    public void registerPayment(int saleId, int userId, String paymentMethod, BigDecimal amount) throws SQLException {
        String sql = "{CALL sp_register_payment(?, ?, ?, ?)}";

        try (Connection conn = ConnectionFactory.getSessionConnection();
             CallableStatement stmt = conn.prepareCall(sql)) {

            stmt.setInt(1, saleId);
            stmt.setInt(2, userId);
            stmt.setString(3, paymentMethod);
            stmt.setBigDecimal(4, amount);
            stmt.execute();
        }
    }

    public void finalizeSale(int saleId, int userId, String paymentMethod, BigDecimal paymentAmount) throws SQLException {
        String sql = "{CALL sp_finalize_sale(?, ?, ?, ?)}";

        try (Connection conn = ConnectionFactory.getSessionConnection();
             CallableStatement stmt = conn.prepareCall(sql)) {

            stmt.setInt(1, saleId);
            stmt.setInt(2, userId);

            if (paymentMethod != null && !paymentMethod.isBlank()) {
                stmt.setString(3, paymentMethod);
            } else {
                stmt.setNull(3, Types.VARCHAR);
            }

            if (paymentAmount != null) {
                stmt.setBigDecimal(4, paymentAmount);
            } else {
                stmt.setNull(4, Types.DECIMAL);
            }

            stmt.execute();
        }
    }

    public void cancelSale(int saleId, int userId, String reason) throws SQLException {
        String sql = "{CALL sp_cancel_sale(?, ?, ?)}";

        try (Connection conn = ConnectionFactory.getSessionConnection();
             CallableStatement stmt = conn.prepareCall(sql)) {

            stmt.setInt(1, saleId);
            stmt.setInt(2, userId);

            if (reason != null && !reason.isBlank()) {
                stmt.setString(3, reason);
            } else {
                stmt.setNull(3, Types.VARCHAR);
            }

            stmt.execute();
        }
    }
}