package service;

import config.SessionContext;
import dao.ProductDAO;
import exception.AccessDeniedException;
import exception.BusinessException;
import exception.OperationNotAllowedException;
import exception.ProductNotFoundException;
import util.LogManager;
import util.SqlExceptionTranslator;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;

/*
* Valida categorias, fornecedores,
* preço não negativo, tipo (PRODUCT/SERVICE)
* e registra todas as operações no LogManager.
* */
public class ProductService {

    private final ProductDAO productDAO = new ProductDAO();

    // ==========================================================
    // CATEGORIAS
    // ==========================================================
    public List<ProductDAO.CategoryRow> listCategories() throws BusinessException {
        try {
            return productDAO.listCategories();
        } catch (SQLException e) {
            throw SqlExceptionTranslator.translate(e);
        }
    }

    public ProductDAO.CategoryRow findCategoryById(int idCategory) throws BusinessException {
        try {
            ProductDAO.CategoryRow category = productDAO.findCategoryById(idCategory);
            if (category == null) {
                throw new OperationNotAllowedException("Categoria não encontrada com ID: " + idCategory);
            }
            return category;
        } catch (SQLException e) {
            throw SqlExceptionTranslator.translate(e);
        }
    }

    public int createCategory(String name, String description, Integer parentCategoryId) throws BusinessException {
        AuthService.requireRoles("CATEGORY_CREATE", "ADMIN", "MANAGER");

        if (name == null || name.isBlank()) {
            throw new OperationNotAllowedException("O nome da categoria é obrigatório.");
        }
        if (parentCategoryId != null) {
            findCategoryById(parentCategoryId);
        }

        try {
            int id = productDAO.insertCategory(name.trim(), normalizeOptional(description), parentCategoryId);
            LogManager.logOperation(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "CATEGORY_CREATE",
                    "SUCCESS",
                    "Categoria #" + id + " cadastrada: " + name.trim()
            );
            return id;
        } catch (SQLException e) {
            BusinessException translated = SqlExceptionTranslator.translate(e);
            logError("CATEGORY_CREATE", translated);
            throw translated;
        }
    }

    public void updateCategory(int idCategory, String name, String description, Integer parentCategoryId) throws BusinessException {
        AuthService.requireRoles("CATEGORY_UPDATE", "ADMIN", "MANAGER");

        findCategoryById(idCategory);
        if (name == null || name.isBlank()) {
            throw new OperationNotAllowedException("O nome da categoria é obrigatório.");
        }
        if (parentCategoryId != null) {
            if (parentCategoryId == idCategory) {
                throw new OperationNotAllowedException("Uma categoria não pode ser pai de si mesma.");
            }
            findCategoryById(parentCategoryId);
        }

        try {
            productDAO.updateCategory(idCategory, name.trim(), normalizeOptional(description), parentCategoryId);
            LogManager.logOperation(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "CATEGORY_UPDATE",
                    "SUCCESS",
                    "Categoria #" + idCategory + " atualizada."
            );
        } catch (SQLException e) {
            BusinessException translated = SqlExceptionTranslator.translate(e);
            logError("CATEGORY_UPDATE", translated);
            throw translated;
        }
    }

    public void deleteCategory(int idCategory) throws BusinessException {
        AuthService.requireRoles("CATEGORY_DELETE", "ADMIN", "MANAGER");

        findCategoryById(idCategory);
        try {
            productDAO.deleteCategory(idCategory);
            LogManager.logOperation(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "CATEGORY_DELETE",
                    "SUCCESS",
                    "Categoria #" + idCategory + " excluída."
            );
        } catch (SQLException e) {
            BusinessException translated = SqlExceptionTranslator.translate(e);
            logError("CATEGORY_DELETE", translated);
            throw translated;
        }
    }

    // ==========================================================
    // PRODUTOS E SERVIÇOS
    // ==========================================================
    public ProductDAO.ProductRow findProductById(int idProduct) throws BusinessException {
        try {
            ProductDAO.ProductRow product = productDAO.findProductById(idProduct);
            if (product == null) {
                throw new ProductNotFoundException("Produto/serviço não encontrado com ID: " + idProduct);
            }
            return product;
        } catch (SQLException e) {
            throw SqlExceptionTranslator.translate(e);
        }
    }

    public int createProduct(
            int categoryId,
            Integer supplierId,
            String name,
            String description,
            String sku,
            String type,
            BigDecimal price,
            BigDecimal minimumInventory
    ) throws BusinessException {
        AuthService.requireRoles("PRODUCT_CREATE", "ADMIN", "MANAGER");

        if (!"PRODUCT".equals(type) && !"SERVICE".equals(type)) {
            throw new OperationNotAllowedException("Tipo inválido. Utilize PRODUCT ou SERVICE.");
        }
        validateProductCommonFields(categoryId, supplierId, name, sku, price);

        if ("PRODUCT".equals(type) && minimumInventory != null && minimumInventory.compareTo(BigDecimal.ZERO) < 0) {
            throw new OperationNotAllowedException("O estoque mínimo não pode ser negativo.");
        }

        try {
            int id = productDAO.insertProduct(
                    categoryId,
                    supplierId,
                    name.trim(),
                    normalizeOptional(description),
                    sku.trim().toUpperCase(),
                    type,
                    price,
                    "PRODUCT".equals(type) ? minimumInventory : null
            );

            LogManager.logOperation(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "PRODUCT_CREATE",
                    "SUCCESS",
                    type + " #" + id + " (" + sku.trim().toUpperCase() + ") cadastrado: " + name.trim()
            );
            return id;

        } catch (SQLException e) {
            BusinessException translated = SqlExceptionTranslator.translate(e);
            logError("PRODUCT_CREATE", translated);
            throw translated;
        }
    }

    public void updateProduct(
            int idProduct,
            int categoryId,
            Integer supplierId,
            String name,
            String description,
            String sku,
            BigDecimal price
    ) throws BusinessException {
        AuthService.requireRoles("PRODUCT_UPDATE", "ADMIN", "MANAGER");

        ProductDAO.ProductRow current = findProductById(idProduct);
        validateProductCommonFields(categoryId, supplierId, name, sku, price);

        try {
            productDAO.updateProduct(
                    idProduct,
                    categoryId,
                    supplierId,
                    name.trim(),
                    normalizeOptional(description),
                    sku.trim().toUpperCase(),
                    price
            );

            String detail = "Produto #" + idProduct + " atualizado.";
            if (current.price().compareTo(price) != 0) {
                detail += " Preço alterado de R$ " + current.price() + " para R$ " + price + " (auditado via trigger).";
            }

            LogManager.logOperation(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "PRODUCT_UPDATE",
                    "SUCCESS",
                    detail
            );

        } catch (SQLException e) {
            BusinessException translated = SqlExceptionTranslator.translate(e);
            logError("PRODUCT_UPDATE", translated);
            throw translated;
        }
    }

    public void toggleProductActive(int idProduct) throws BusinessException {
        AuthService.requireRoles("PRODUCT_UPDATE", "ADMIN", "MANAGER");

        ProductDAO.ProductRow current = findProductById(idProduct);
        boolean newStatus = !current.active();

        try {
            productDAO.setProductActive(idProduct, newStatus);
            LogManager.logOperation(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "PRODUCT_STATUS_UPDATE",
                    "SUCCESS",
                    "Produto #" + idProduct + (newStatus ? " ativado." : " desativado.")
            );
        } catch (SQLException e) {
            BusinessException translated = SqlExceptionTranslator.translate(e);
            logError("PRODUCT_STATUS_UPDATE", translated);
            throw translated;
        }
    }

    public void deleteProduct(int idProduct) throws BusinessException {
        AuthService.requireRoles("EXCLUIR_PRODUTO", "ADMIN", "MANAGER");

        findProductById(idProduct);
        try {
            productDAO.deleteProduct(idProduct);
            LogManager.logOperation(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "EXCLUIR_PRODUTO",
                    "SUCCESS",
                    "Produto #" + idProduct + " excluído (auditado via trigger)."
            );
        } catch (SQLException e) {
            BusinessException translated = SqlExceptionTranslator.translate(e);
            logError("EXCLUIR_PRODUTO", translated);
            throw translated;
        }
    }

    private void validateProductCommonFields(
            int categoryId,
            Integer supplierId,
            String name,
            String sku,
            BigDecimal price
    ) throws BusinessException {
        if (name == null || name.isBlank()) {
            throw new OperationNotAllowedException("O nome do produto/serviço é obrigatório.");
        }
        if (sku == null || sku.isBlank()) {
            throw new OperationNotAllowedException("O código SKU é obrigatório.");
        }
        if (price == null || price.compareTo(BigDecimal.ZERO) < 0) {
            throw new OperationNotAllowedException("O preço não pode ser negativo.");
        }

        findCategoryById(categoryId);

        if (supplierId != null) {
            try {
                if (!productDAO.supplierExists(supplierId)) {
                    throw new OperationNotAllowedException("Fornecedor não encontrado com ID: " + supplierId);
                }
            } catch (SQLException e) {
                throw SqlExceptionTranslator.translate(e);
            }
        }
    }

    private String normalizeOptional(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }

    private void logError(String operation, BusinessException translated) {
        LogManager.logOperation(
                SessionContext.getUserId(),
                SessionContext.getUsername(),
                operation,
                translated instanceof AccessDeniedException ? "PERMISSION_DENIED" : "ERROR",
                translated.getMessage()
        );
    }
}