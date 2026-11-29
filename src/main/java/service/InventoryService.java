package service;

import config.SessionContext;
import dao.InventoryDAO;
import exception.AccessDeniedException;
import exception.BusinessException;
import exception.InsufficientStockException;
import exception.OperationNotAllowedException;
import exception.ProductNotFoundException;
import util.LogManager;
import util.SqlExceptionTranslator;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

/*
* Garante a barreira de permissão na aplicação,
* traduz qualquer bloqueio da procedure (SERVICE, saldo insuficiente, produto inexistente) para as exceções customizadas
* e registra sucesso/rollback no LogManager.
* */
public class InventoryService {

    private final InventoryDAO inventoryDAO = new InventoryDAO();

    public void registerMovement(
            int productId,
            String movementType,
            BigDecimal quantity,
            String reason
    ) throws BusinessException {
        AuthService.requireRoles("INVENTORY_MOVEMENT", "ADMIN", "MANAGER", "STOCK_CLERK");

        if (quantity == null || quantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new OperationNotAllowedException("A quantidade informada deve ser maior que zero.");
        }

        Map<String, String> logFields = new LinkedHashMap<>();
        logFields.put("produto_id", String.valueOf(productId));
        logFields.put("tipo", movementType);
        logFields.put("quantidade", quantity.toPlainString());

        try {
            inventoryDAO.registerMovement(
                    productId,
                    SessionContext.getUserId(),
                    movementType,
                    quantity,
                    reason
            );

            LogManager.logOperation(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "INVENTORY_MOVEMENT",
                    "SUCCESS",
                    "Movimentação " + movementType + " de " + quantity + " un. no produto #" + productId
                            + (reason != null && !reason.isBlank() ? " | Motivo: " + reason : ""),
                    logFields
            );

        } catch (SQLException e) {
            BusinessException translated = SqlExceptionTranslator.translate(e);
            String result = (translated instanceof AccessDeniedException)
                    ? "PERMISSION_DENIED"
                    : (translated instanceof InsufficientStockException ? "ROLLBACK" : "ERROR");

            logFields.put("motivo", translated.getMessage());
            LogManager.logOperation(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "INVENTORY_MOVEMENT",
                    result,
                    "Falha na movimentação do produto #" + productId + ": " + translated.getMessage(),
                    logFields
            );
            throw translated;
        }
    }

    public void updateMinimumInventory(int productId, BigDecimal minimumInventory) throws BusinessException {
        AuthService.requireRoles("INVENTORY_MIN_UPDATE", "ADMIN", "MANAGER", "STOCK_CLERK");

        if (minimumInventory == null || minimumInventory.compareTo(BigDecimal.ZERO) < 0) {
            throw new OperationNotAllowedException("O estoque mínimo não pode ser negativo.");
        }

        try {
            String type = inventoryDAO.findProductType(productId);
            if (type == null) {
                throw new ProductNotFoundException("Produto não encontrado com ID: " + productId);
            }
            if ("SERVICE".equals(type)) {
                throw new OperationNotAllowedException("Serviços não possuem estoque mínimo.");
            }

            inventoryDAO.updateMinimumInventory(productId, minimumInventory);

            LogManager.logOperation(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "INVENTORY_MIN_UPDATE",
                    "SUCCESS",
                    "Estoque mínimo do produto #" + productId + " atualizado para " + minimumInventory
            );

        } catch (SQLException e) {
            BusinessException translated = SqlExceptionTranslator.translate(e);
            LogManager.logOperation(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "INVENTORY_MIN_UPDATE",
                    translated instanceof AccessDeniedException ? "PERMISSION_DENIED" : "ERROR",
                    translated.getMessage()
            );
            throw translated;
        }
    }
}