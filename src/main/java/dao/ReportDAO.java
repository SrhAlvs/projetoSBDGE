package dao;

import config.ConnectionFactory;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/*
* Consulta todas as views e a tabela access_log usando ConnectionFactory.getSessionConnection(),
* respeitando automaticamente as permissões reais de cada role no MariaDB.
* Os records internos mantêm o código tipado sem precisar criar 8 arquivos extras em model/.
* */
public class ReportDAO {

    public record CatalogRow(
            int idProduct,
            String sku,
            String productName,
            String type,
            String categoryName,
            String parentCategoryName,
            String supplierName,
            BigDecimal price,
            BigDecimal stockQuantity,
            BigDecimal minimumInventory,
            String stockStatus,
            boolean active
    ) {}

    public record LowStockRow(
            int idProduct,
            String sku,
            String productName,
            String categoryName,
            String supplierName,
            BigDecimal currentQuantity,
            BigDecimal minimumInventory,
            BigDecimal missingQuantity,
            Timestamp lastStockUpdate
    ) {}

    public record MovementRow(
            int idMovement,
            Timestamp createdAt,
            String movementType,
            int idProduct,
            String sku,
            String productName,
            BigDecimal quantity,
            Integer saleId,
            String performedBy,
            String reason
    ) {}

    public record SaleSummaryRow(
            int idSale,
            Timestamp saleDate,
            String status,
            String customerName,
            String customerDocument,
            String salespersonName,
            int itemCount,
            BigDecimal totalAmount,
            BigDecimal totalPaid,
            BigDecimal remainingBalance
    ) {}

    public record SaleItemRow(
            int idSaleItem,
            int saleId,
            String sku,
            String productName,
            String productType,
            String categoryName,
            BigDecimal quantity,
            BigDecimal unitPrice,
            BigDecimal subtotal
    ) {}

    public record AuditRow(
            int idAuditLog,
            Timestamp createdAt,
            String username,
            String employeeName,
            String operation,
            String tableName,
            int recordId,
            String oldValue,
            String newValue
    ) {}

    public record OperationLogRow(
            int idOperationLog,
            Timestamp createdAt,
            String username,
            String operation,
            String result,
            String description
    ) {}

    public record AccessLogRow(
            int idAccessLog,
            Timestamp createdAt,
            String providedUsername,
            String event
    ) {}

    public List<CatalogRow> listProductCatalog(boolean onlyPhysicalProducts) throws SQLException {
        String sql = onlyPhysicalProducts
                ? "SELECT * FROM vw_product_catalog WHERE type = 'PRODUCT' ORDER BY id_product"
                : "SELECT * FROM vw_product_catalog ORDER BY type, id_product";

        List<CatalogRow> list = new ArrayList<>();
        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                list.add(new CatalogRow(
                        rs.getInt("id_product"),
                        rs.getString("sku"),
                        rs.getString("product_name"),
                        rs.getString("type"),
                        rs.getString("category_name"),
                        rs.getString("parent_category_name"),
                        rs.getString("supplier_name"),
                        rs.getBigDecimal("price"),
                        rs.getBigDecimal("stock_quantity"),
                        rs.getBigDecimal("minimum_inventory"),
                        rs.getString("stock_status"),
                        rs.getBoolean("is_active")
                ));
            }
        }
        return list;
    }

    public List<LowStockRow> listLowInventoryAlerts() throws SQLException {
        String sql = "SELECT * FROM vw_low_inventory_alert ORDER BY missing_quantity DESC";
        List<LowStockRow> list = new ArrayList<>();

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                list.add(new LowStockRow(
                        rs.getInt("id_product"),
                        rs.getString("sku"),
                        rs.getString("product_name"),
                        rs.getString("category_name"),
                        rs.getString("supplier_name"),
                        rs.getBigDecimal("current_quantity"),
                        rs.getBigDecimal("minimum_inventory"),
                        rs.getBigDecimal("missing_quantity"),
                        rs.getTimestamp("last_stock_update")
                ));
            }
        }
        return list;
    }

    public List<MovementRow> listInventoryMovements(int limit) throws SQLException {
        String sql = "SELECT * FROM vw_inventory_movement_history ORDER BY id_inventory_movement DESC LIMIT ?";
        List<MovementRow> list = new ArrayList<>();

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, limit);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Integer saleId = rs.getObject("sale_id") != null ? rs.getInt("sale_id") : null;
                    list.add(new MovementRow(
                            rs.getInt("id_inventory_movement"),
                            rs.getTimestamp("created_at"),
                            rs.getString("movement_type"),
                            rs.getInt("id_product"),
                            rs.getString("sku"),
                            rs.getString("product_name"),
                            rs.getBigDecimal("quantity"),
                            saleId,
                            rs.getString("performed_by"),
                            rs.getString("reason")
                    ));
                }
            }
        }
        return list;
    }

    public List<SaleSummaryRow> listSalesSummary(String statusFilter) throws SQLException {
        boolean hasFilter = statusFilter != null && !statusFilter.isBlank();
        String sql = hasFilter
                ? "SELECT * FROM vw_sale_summary WHERE status = ? ORDER BY id_sale DESC"
                : "SELECT * FROM vw_sale_summary ORDER BY id_sale DESC";

        List<SaleSummaryRow> list = new ArrayList<>();
        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            if (hasFilter) {
                stmt.setString(1, statusFilter);
            }
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    list.add(new SaleSummaryRow(
                            rs.getInt("id_sale"),
                            rs.getTimestamp("sale_date"),
                            rs.getString("status"),
                            rs.getString("customer_name"),
                            rs.getString("customer_document"),
                            rs.getString("salesperson_name"),
                            rs.getInt("item_count"),
                            rs.getBigDecimal("total_amount"),
                            rs.getBigDecimal("total_paid"),
                            rs.getBigDecimal("remaining_balance")
                    ));
                }
            }
        }
        return list;
    }

    public List<SaleItemRow> listSaleDetailedItems(int saleId) throws SQLException {
        String sql = "SELECT * FROM vw_sale_detailed_items WHERE sale_id = ? ORDER BY id_sale_item";
        List<SaleItemRow> list = new ArrayList<>();

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, saleId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    list.add(new SaleItemRow(
                            rs.getInt("id_sale_item"),
                            rs.getInt("sale_id"),
                            rs.getString("sku"),
                            rs.getString("product_name"),
                            rs.getString("product_type"),
                            rs.getString("category_name"),
                            rs.getBigDecimal("quantity"),
                            rs.getBigDecimal("unit_price"),
                            rs.getBigDecimal("subtotal")
                    ));
                }
            }
        }
        return list;
    }

    public List<AuditRow> listAuditHistory(int limit) throws SQLException {
        String sql = "SELECT * FROM vw_audit_history ORDER BY id_audit_log DESC LIMIT ?";
        List<AuditRow> list = new ArrayList<>();

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, limit);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    list.add(new AuditRow(
                            rs.getInt("id_audit_log"),
                            rs.getTimestamp("created_at"),
                            rs.getString("username"),
                            rs.getString("employee_name"),
                            rs.getString("operation"),
                            rs.getString("table_name"),
                            rs.getInt("record_id"),
                            rs.getString("old_value"),
                            rs.getString("new_value")
                    ));
                }
            }
        }
        return list;
    }

    public List<OperationLogRow> listOperationLogs(int limit) throws SQLException {
        String sql = "SELECT * FROM vw_operation_log_history ORDER BY id_operation_log DESC LIMIT ?";
        List<OperationLogRow> list = new ArrayList<>();

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, limit);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    list.add(new OperationLogRow(
                            rs.getInt("id_operation_log"),
                            rs.getTimestamp("created_at"),
                            rs.getString("username"),
                            rs.getString("operation"),
                            rs.getString("result"),
                            rs.getString("description")
                    ));
                }
            }
        }
        return list;
    }

    public List<AccessLogRow> listAccessLogs(int limit) throws SQLException {
        String sql = "SELECT id_access_log, created_at, provided_username, event FROM access_log ORDER BY id_access_log DESC LIMIT ?";
        List<AccessLogRow> list = new ArrayList<>();

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, limit);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    list.add(new AccessLogRow(
                            rs.getInt("id_access_log"),
                            rs.getTimestamp("created_at"),
                            rs.getString("provided_username"),
                            rs.getString("event")
                    ));
                }
            }
        }
        return list;
    }
}