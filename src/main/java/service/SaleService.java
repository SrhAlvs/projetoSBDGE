package service;

import config.SessionContext;
import dao.SaleDAO;
import exception.AccessDeniedException;
import exception.BusinessException;
import exception.CustomerNotFoundException;
import exception.InsufficientStockException;
import exception.InvalidPaymentException;
import exception.OperationNotAllowedException;
import exception.ProductNotFoundException;
import util.LogManager;
import util.SqlExceptionTranslator;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/*
* Aplica as validações de negócio,
* lança as exceções customizadas
* e grava os logs no formato exigido nos slides
* (incluindo RESULTADO=ROLLBACK e motivo=ESTOQUE_INSUFICIENTE).
* */
public class SaleService {

    private final SaleDAO saleDAO = new SaleDAO();

    public List<SaleDAO.CustomerBasic> listCustomersBasic() throws BusinessException {
        try {
            return saleDAO.listCustomersBasic();
        } catch (SQLException e) {
            throw SqlExceptionTranslator.translate(e);
        }
    }

    public SaleDAO.SaleFinancialStatus getSaleStatus(int saleId) throws BusinessException {
        try {
            SaleDAO.SaleFinancialStatus status = saleDAO.getSaleFinancialStatus(saleId);
            if (status == null) {
                throw new OperationNotAllowedException("Venda #" + saleId + " não encontrada.");
            }
            return status;
        } catch (SQLException e) {
            throw SqlExceptionTranslator.translate(e);
        }
    }

    public int createSale(Integer customerId) throws BusinessException {
        AuthService.requireRoles("SALE_CREATE", "ADMIN", "MANAGER", "SALESPERSON");

        try {
            if (customerId != null && !saleDAO.customerExists(customerId)) {
                throw new CustomerNotFoundException("Cliente não encontrado com ID: " + customerId);
            }

            int saleId = saleDAO.createSale(customerId, SessionContext.getEmployeeId());

            Map<String, String> fields = new LinkedHashMap<>();
            fields.put("venda", String.valueOf(saleId));
            fields.put("cliente_id", customerId != null ? String.valueOf(customerId) : "NAO_IDENTIFICADO");

            LogManager.logOperation(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "SALE_CREATE",
                    "SUCCESS",
                    "Venda #" + saleId + " aberta com status PENDING.",
                    fields
            );
            return saleId;

        } catch (SQLException e) {
            BusinessException translated = SqlExceptionTranslator.translate(e);
            LogManager.logOperation(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "SALE_CREATE",
                    translated instanceof AccessDeniedException ? "PERMISSION_DENIED" : "ERROR",
                    translated.getMessage()
            );
            throw translated;
        }
    }

    public void addItem(int saleId, int productId, BigDecimal quantity) throws BusinessException {
        AuthService.requireRoles("SALE_ADD_ITEM", "ADMIN", "MANAGER", "SALESPERSON");

        if (quantity == null || quantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new OperationNotAllowedException("A quantidade do item deve ser maior que zero.");
        }

        try {
            SaleDAO.SaleFinancialStatus status = getSaleStatus(saleId);
            if (!"PENDING".equals(status.status())) {
                throw new OperationNotAllowedException("Só é possível adicionar itens em vendas com status PENDING.");
            }

            Boolean isActive = saleDAO.findProductActiveStatus(productId);
            if (isActive == null) {
                throw new ProductNotFoundException("Produto ou serviço não encontrado com ID: " + productId);
            }
            if (!isActive) {
                throw new OperationNotAllowedException("Este produto/serviço está inativo e não pode ser vendido.");
            }

            // Passa null no preço para acionar automaticamente a trigger trg_sale_item_set_price
            saleDAO.addSaleItem(saleId, productId, quantity, null);

        } catch (SQLException e) {
            throw SqlExceptionTranslator.translate(e);
        }
    }

    public void removeItem(int saleId, int saleItemId) throws BusinessException {
        AuthService.requireRoles("SALE_REMOVE_ITEM", "ADMIN", "MANAGER", "SALESPERSON");

        try {
            SaleDAO.SaleFinancialStatus status = getSaleStatus(saleId);
            if (!"PENDING".equals(status.status())) {
                throw new OperationNotAllowedException("Só é possível remover itens de vendas com status PENDING.");
            }

            boolean removed = saleDAO.removeSaleItem(saleId, saleItemId);
            if (!removed) {
                throw new OperationNotAllowedException("Item #" + saleItemId + " não encontrado na venda #" + saleId + ".");
            }

        } catch (SQLException e) {
            throw SqlExceptionTranslator.translate(e);
        }
    }

    public void registerPartialPayment(int saleId, String paymentMethod, BigDecimal amount) throws BusinessException {
        AuthService.requireRoles("PAYMENT_REGISTER", "ADMIN", "MANAGER", "SALESPERSON");

        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidPaymentException("O valor do pagamento deve ser maior que zero.");
        }

        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("venda", String.valueOf(saleId));
        fields.put("metodo", paymentMethod);
        fields.put("valor", amount.toPlainString());

        try {
            saleDAO.registerPayment(saleId, SessionContext.getUserId(), paymentMethod, amount);

        } catch (SQLException e) {
            BusinessException translated = SqlExceptionTranslator.translate(e);
            fields.put("motivo", translated.getMessage());
            LogManager.logOperation(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "PAYMENT_REGISTER",
                    translated instanceof AccessDeniedException ? "PERMISSION_DENIED" : "ROLLBACK",
                    "Falha ao registrar pagamento na venda #" + saleId + ": " + translated.getMessage(),
                    fields
            );
            throw translated;
        }
    }

    public void finalizeSale(int saleId, String paymentMethod, BigDecimal paymentAmount) throws BusinessException {
        AuthService.requireRoles("SALE_FINALIZE", "ADMIN", "MANAGER", "SALESPERSON");

        if (paymentAmount != null && paymentAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidPaymentException("O valor do pagamento final deve ser maior que zero.");
        }

        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("venda", String.valueOf(saleId));

        try {
            saleDAO.finalizeSale(saleId, SessionContext.getUserId(), paymentMethod, paymentAmount);

            LogManager.logOperation(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "VENDA",
                    "SUCCESS",
                    "Venda #" + saleId + " finalizada com sucesso.",
                    fields
            );

        } catch (SQLException e) {
            BusinessException translated = SqlExceptionTranslator.translate(e);
            String result;
            if (translated instanceof AccessDeniedException) {
                result = "PERMISSION_DENIED";
            } else if (translated instanceof InsufficientStockException) {
                result = "ROLLBACK";
                fields.put("motivo", "ESTOQUE_INSUFICIENTE");
            } else if (translated instanceof InvalidPaymentException) {
                result = "ROLLBACK";
                fields.put("motivo", "PAGAMENTO_INSUFICIENTE");
            } else {
                result = "ROLLBACK";
                fields.put("motivo", translated.getMessage());
            }

            LogManager.logOperation(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "VENDA",
                    result,
                    "Transação revertida na venda #" + saleId + ": " + translated.getMessage(),
                    fields
            );
            throw translated;
        }
    }

    public void cancelSale(int saleId, String reason) throws BusinessException {
        AuthService.requireRoles("SALE_CANCEL", "ADMIN", "MANAGER");

        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("venda", String.valueOf(saleId));
        if (reason != null && !reason.isBlank()) {
            fields.put("motivo", reason);
        }

        try {
            saleDAO.cancelSale(saleId, SessionContext.getUserId(), reason);

            LogManager.logOperation(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "SALE_CANCEL",
                    "SUCCESS",
                    "Venda #" + saleId + " cancelada.",
                    fields
            );

        } catch (SQLException e) {
            BusinessException translated = SqlExceptionTranslator.translate(e);
            fields.put("erro", translated.getMessage());
            LogManager.logOperation(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "SALE_CANCEL",
                    translated instanceof AccessDeniedException ? "PERMISSION_DENIED" : "ROLLBACK",
                    "Falha ao cancelar venda #" + saleId + ": " + translated.getMessage(),
                    fields
            );
            throw translated;
        }
    }
}