package dao;

import config.ConnectionFactory;

import java.math.BigDecimal;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;

/*
* Invoca a procedure sp_register_inventory_movement via CallableStatement
* e permite atualizar o estoque mínimo de produtos físicos.
* */
public class InventoryDAO {

    public void registerMovement(
            int productId,
            int userId,
            String movementType,
            BigDecimal quantity,
            String reason
    ) throws SQLException {
        String sql = "{CALL sp_register_inventory_movement(?, ?, ?, ?, ?, ?)}";

        try (Connection conn = ConnectionFactory.getSessionConnection();
             CallableStatement stmt = conn.prepareCall(sql)) {

            stmt.setInt(1, productId);
            stmt.setInt(2, userId);
            stmt.setNull(3, Types.INTEGER); // Movimentação manual (não vinculada a venda)
            stmt.setString(4, movementType);
            stmt.setBigDecimal(5, quantity);
            stmt.setString(6, reason);

            stmt.execute();
        }
    }

    public String findProductType(int productId) throws SQLException {
        String sql = "SELECT type FROM product WHERE id_product = ?";
        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, productId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getString("type") : null;
            }
        }
    }

    public void updateMinimumInventory(int productId, BigDecimal minimumInventory) throws SQLException {
        String updateSql = "UPDATE inventory SET minimum_inventory = ? WHERE product_id = ?";
        String insertSql = "INSERT INTO inventory (product_id, quantity, minimum_inventory) VALUES (?, 0.000, ?)";

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement updateStmt = conn.prepareStatement(updateSql)) {

            updateStmt.setBigDecimal(1, minimumInventory);
            updateStmt.setInt(2, productId);
            int affected = updateStmt.executeUpdate();

            if (affected == 0) {
                try (PreparedStatement insertStmt = conn.prepareStatement(insertSql)) {
                    insertStmt.setInt(1, productId);
                    insertStmt.setBigDecimal(2, minimumInventory);
                    insertStmt.executeUpdate();
                }
            }
        }
    }
}