package dao;

import config.ConnectionFactory;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/*
* Gerencia category e product.
* Ao inserir um item do tipo PRODUCT,
* abre uma transação (setAutoCommit(false)) para criar o produto
* e o seu registro inicial em inventory de forma atômica;
* para SERVICE, cria apenas o registro em product.
* */
public class ProductDAO {

    public record CategoryRow(
            int idCategory,
            String name,
            String description,
            Integer parentCategoryId,
            String parentCategoryName
    ) {}

    public record ProductRow(
            int idProduct,
            int categoryId,
            Integer supplierId,
            String name,
            String description,
            String sku,
            String type,
            BigDecimal price,
            boolean active
    ) {}

    // ==========================================================
    // CATEGORIAS
    // ==========================================================
    public List<CategoryRow> listCategories() throws SQLException {
        String sql = """
                SELECT c.id_category, c.name, c.description, c.parent_category_id, pc.name AS parent_name
                FROM category c
                LEFT JOIN category pc ON pc.id_category = c.parent_category_id
                ORDER BY COALESCE(c.parent_category_id, c.id_category), c.parent_category_id IS NOT NULL, c.id_category
                """;
        List<CategoryRow> list = new ArrayList<>();

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                Integer parentId = rs.getObject("parent_category_id") != null
                        ? rs.getInt("parent_category_id")
                        : null;
                list.add(new CategoryRow(
                        rs.getInt("id_category"),
                        rs.getString("name"),
                        rs.getString("description"),
                        parentId,
                        rs.getString("parent_name")
                ));
            }
        }
        return list;
    }

    public CategoryRow findCategoryById(int idCategory) throws SQLException {
        String sql = """
                SELECT c.id_category, c.name, c.description, c.parent_category_id, pc.name AS parent_name
                FROM category c
                LEFT JOIN category pc ON pc.id_category = c.parent_category_id
                WHERE c.id_category = ?
                """;

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, idCategory);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    Integer parentId = rs.getObject("parent_category_id") != null
                            ? rs.getInt("parent_category_id")
                            : null;
                    return new CategoryRow(
                            rs.getInt("id_category"),
                            rs.getString("name"),
                            rs.getString("description"),
                            parentId,
                            rs.getString("parent_name")
                    );
                }
            }
        }
        return null;
    }

    public int insertCategory(String name, String description, Integer parentCategoryId) throws SQLException {
        String sql = "INSERT INTO category (name, description, parent_category_id) VALUES (?, ?, ?)";

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            stmt.setString(1, name);
            setOptionalString(stmt, 2, description);
            setOptionalInt(stmt, 3, parentCategoryId);
            stmt.executeUpdate();

            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
        }
        throw new SQLException("Não foi possível obter o ID da categoria cadastrada.");
    }

    public void updateCategory(int idCategory, String name, String description, Integer parentCategoryId) throws SQLException {
        String sql = "UPDATE category SET name = ?, description = ?, parent_category_id = ? WHERE id_category = ?";

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, name);
            setOptionalString(stmt, 2, description);
            setOptionalInt(stmt, 3, parentCategoryId);
            stmt.setInt(4, idCategory);
            stmt.executeUpdate();
        }
    }

    public void deleteCategory(int idCategory) throws SQLException {
        String sql = "DELETE FROM category WHERE id_category = ?";

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, idCategory);
            stmt.executeUpdate();
        }
    }

    // ==========================================================
    // PRODUTOS E SERVIÇOS
    // ==========================================================
    public ProductRow findProductById(int idProduct) throws SQLException {
        String sql = """
                SELECT id_product, category_id, supplier_id, name, description, sku, type, price, is_active
                FROM product
                WHERE id_product = ?
                """;

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, idProduct);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    Integer supplierId = rs.getObject("supplier_id") != null
                            ? rs.getInt("supplier_id")
                            : null;
                    return new ProductRow(
                            rs.getInt("id_product"),
                            rs.getInt("category_id"),
                            supplierId,
                            rs.getString("name"),
                            rs.getString("description"),
                            rs.getString("sku"),
                            rs.getString("type"),
                            rs.getBigDecimal("price"),
                            rs.getBoolean("is_active")
                    );
                }
            }
        }
        return null;
    }

    public boolean supplierExists(int supplierId) throws SQLException {
        String sql = "SELECT 1 FROM supplier WHERE id_supplier = ?";
        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, supplierId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    // Transação atômica: cadastra product (disparando trg_audit_product_insert)
    // e cria o registro inicial em inventory caso seja um produto físico (PRODUCT)
    public int insertProduct(
            int categoryId,
            Integer supplierId,
            String name,
            String description,
            String sku,
            String type,
            BigDecimal price,
            BigDecimal minimumInventory
    ) throws SQLException {
        String productSql = """
                INSERT INTO product (category_id, supplier_id, name, description, sku, type, price)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
        String inventorySql = "INSERT INTO inventory (product_id, quantity, minimum_inventory) VALUES (?, 0.000, ?)";

        try (Connection conn = ConnectionFactory.getSessionConnection()) {
            conn.setAutoCommit(false);
            try {
                int productId;
                try (PreparedStatement stmt = conn.prepareStatement(productSql, Statement.RETURN_GENERATED_KEYS)) {
                    stmt.setInt(1, categoryId);
                    setOptionalInt(stmt, 2, supplierId);
                    stmt.setString(3, name);
                    setOptionalString(stmt, 4, description);
                    stmt.setString(5, sku);
                    stmt.setString(6, type);
                    stmt.setBigDecimal(7, price);
                    stmt.executeUpdate();

                    try (ResultSet keys = stmt.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("Não foi possível obter o ID do produto cadastrado.");
                        }
                        productId = keys.getInt(1);
                    }
                }

                if ("PRODUCT".equals(type)) {
                    try (PreparedStatement invStmt = conn.prepareStatement(inventorySql)) {
                        invStmt.setInt(1, productId);
                        invStmt.setBigDecimal(2, minimumInventory != null ? minimumInventory : BigDecimal.ZERO);
                        invStmt.executeUpdate();
                    }
                }

                conn.commit();
                return productId;

            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    // Dispara automaticamente trg_audit_product_update com @current_user_id da sessão
    public void updateProduct(
            int idProduct,
            int categoryId,
            Integer supplierId,
            String name,
            String description,
            String sku,
            BigDecimal price
    ) throws SQLException {
        String sql = """
                UPDATE product
                SET category_id = ?, supplier_id = ?, name = ?, description = ?, sku = ?, price = ?
                WHERE id_product = ?
                """;

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, categoryId);
            setOptionalInt(stmt, 2, supplierId);
            stmt.setString(3, name);
            setOptionalString(stmt, 4, description);
            stmt.setString(5, sku);
            stmt.setBigDecimal(6, price);
            stmt.setInt(7, idProduct);
            stmt.executeUpdate();
        }
    }

    public void setProductActive(int idProduct, boolean active) throws SQLException {
        String sql = "UPDATE product SET is_active = ? WHERE id_product = ?";

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setBoolean(1, active);
            stmt.setInt(2, idProduct);
            stmt.executeUpdate();
        }
    }

    // Dispara automaticamente trg_audit_product_delete (se não violar ON DELETE RESTRICT)
    public void deleteProduct(int idProduct) throws SQLException {
        String sql = "DELETE FROM product WHERE id_product = ?";

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, idProduct);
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

    private void setOptionalInt(PreparedStatement stmt, int index, Integer value) throws SQLException {
        if (value != null) {
            stmt.setInt(index, value);
        } else {
            stmt.setNull(index, Types.INTEGER);
        }
    }
}