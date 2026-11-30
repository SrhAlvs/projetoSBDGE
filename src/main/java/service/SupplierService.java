package service;

import config.SessionContext;
import dao.SupplierDAO;
import exception.AccessDeniedException;
import exception.BusinessException;
import exception.OperationNotAllowedException;
import util.LogManager;
import util.SqlExceptionTranslator;

import java.sql.SQLException;
import java.util.List;

/*
* Restringe alterações a ADMIN e MANAGER,
* valida o CNPJ (14 caracteres),
* permite ativar/desativar sem quebrar histórico de produtos
* e grava os logs.
* */
public class SupplierService {

    private final SupplierDAO supplierDAO = new SupplierDAO();

    public List<SupplierDAO.SupplierRow> listAll() throws BusinessException {
        AuthService.requireRoles("SUPPLIER_LIST", "ADMIN", "MANAGER", "STOCK_CLERK", "VIEWER");
        try {
            return supplierDAO.listAll();
        } catch (SQLException e) {
            throw SqlExceptionTranslator.translate(e);
        }
    }

    public SupplierDAO.SupplierRow findById(int idSupplier) throws BusinessException {
        AuthService.requireRoles("SUPPLIER_LIST", "ADMIN", "MANAGER", "STOCK_CLERK", "VIEWER");
        try {
            SupplierDAO.SupplierRow supplier = supplierDAO.findById(idSupplier);
            if (supplier == null) {
                throw new OperationNotAllowedException("Fornecedor não encontrado com ID: " + idSupplier);
            }
            return supplier;
        } catch (SQLException e) {
            throw SqlExceptionTranslator.translate(e);
        }
    }

    public int create(String companyName, String tradeName, String cnpj, String email) throws BusinessException {
        AuthService.requireRoles("SUPPLIER_CREATE", "ADMIN", "MANAGER");

        String cleanCnpj = sanitizeCnpj(cnpj);
        validateSupplierFields(companyName, cleanCnpj);

        try {
            int id = supplierDAO.insert(
                    companyName.trim(),
                    normalizeOptional(tradeName),
                    cleanCnpj,
                    normalizeOptional(email)
            );
            LogManager.logOperation(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "SUPPLIER_CREATE",
                    "SUCCESS",
                    "Fornecedor #" + id + " cadastrado: " + companyName.trim()
            );
            return id;
        } catch (SQLException e) {
            BusinessException translated = SqlExceptionTranslator.translate(e);
            logError("SUPPLIER_CREATE", translated);
            throw translated;
        }
    }

    public void update(int idSupplier, String companyName, String tradeName, String cnpj, String email) throws BusinessException {
        AuthService.requireRoles("SUPPLIER_UPDATE", "ADMIN", "MANAGER");

        findById(idSupplier);
        String cleanCnpj = sanitizeCnpj(cnpj);
        validateSupplierFields(companyName, cleanCnpj);

        try {
            supplierDAO.update(
                    idSupplier,
                    companyName.trim(),
                    normalizeOptional(tradeName),
                    cleanCnpj,
                    normalizeOptional(email)
            );
            LogManager.logOperation(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "SUPPLIER_UPDATE",
                    "SUCCESS",
                    "Fornecedor #" + idSupplier + " atualizado."
            );
        } catch (SQLException e) {
            BusinessException translated = SqlExceptionTranslator.translate(e);
            logError("SUPPLIER_UPDATE", translated);
            throw translated;
        }
    }

    public void toggleActive(int idSupplier) throws BusinessException {
        AuthService.requireRoles("SUPPLIER_UPDATE", "ADMIN", "MANAGER");

        SupplierDAO.SupplierRow current = findById(idSupplier);
        boolean newStatus = !current.active();

        try {
            supplierDAO.setActive(idSupplier, newStatus);
            LogManager.logOperation(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "SUPPLIER_STATUS_UPDATE",
                    "SUCCESS",
                    "Fornecedor #" + idSupplier + (newStatus ? " ativado." : " desativado.")
            );
        } catch (SQLException e) {
            BusinessException translated = SqlExceptionTranslator.translate(e);
            logError("SUPPLIER_STATUS_UPDATE", translated);
            throw translated;
        }
    }

    public void delete(int idSupplier) throws BusinessException {
        AuthService.requireRoles("SUPPLIER_DELETE", "ADMIN", "MANAGER");

        findById(idSupplier);
        try {
            supplierDAO.delete(idSupplier);
            LogManager.logOperation(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "SUPPLIER_DELETE",
                    "SUCCESS",
                    "Fornecedor #" + idSupplier + " excluído."
            );
        } catch (SQLException e) {
            BusinessException translated = SqlExceptionTranslator.translate(e);
            logError("SUPPLIER_DELETE", translated);
            throw translated;
        }
    }

    private String sanitizeCnpj(String cnpj) {
        return cnpj == null ? "" : cnpj.replaceAll("[^0-9A-Za-z]", "").trim();
    }

    private String normalizeOptional(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }

    private void validateSupplierFields(String companyName, String cleanCnpj) throws OperationNotAllowedException {
        if (companyName == null || companyName.isBlank()) {
            throw new OperationNotAllowedException("A razão social do fornecedor é obrigatória.");
        }
        if (cleanCnpj.length() != 14) {
            throw new OperationNotAllowedException("Informe um CNPJ válido com 14 caracteres.");
        }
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