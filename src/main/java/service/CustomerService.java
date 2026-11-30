package service;

import config.SessionContext;
import dao.CustomerDAO;
import exception.AccessDeniedException;
import exception.BusinessException;
import exception.CustomerNotFoundException;
import exception.OperationNotAllowedException;
import util.LogManager;
import util.SqlExceptionTranslator;

import java.sql.SQLException;
import java.util.List;

/*
* Valida CPF/CNPJ,
* converte e-mail vazio em NULL (para não conflitar com a restrição UNIQUE da coluna email),
* dispara CustomerNotFoundException quando o ID não existe
* e grava tudo no LogManager.
* */
public class CustomerService {

    private final CustomerDAO customerDAO = new CustomerDAO();

    public List<CustomerDAO.CustomerRow> listAll() throws BusinessException {
        AuthService.requireRoles("CUSTOMER_LIST", "ADMIN", "MANAGER", "SALESPERSON", "VIEWER");
        try {
            return customerDAO.listAll();
        } catch (SQLException e) {
            throw SqlExceptionTranslator.translate(e);
        }
    }

    public CustomerDAO.CustomerRow findById(int idCustomer) throws BusinessException {
        AuthService.requireRoles("CUSTOMER_LIST", "ADMIN", "MANAGER", "SALESPERSON", "VIEWER");
        try {
            CustomerDAO.CustomerRow customer = customerDAO.findById(idCustomer);
            if (customer == null) {
                throw new CustomerNotFoundException("Cliente não encontrado com ID: " + idCustomer);
            }
            return customer;
        } catch (SQLException e) {
            throw SqlExceptionTranslator.translate(e);
        }
    }

    public int create(String name, String cpfCnpj, String email) throws BusinessException {
        AuthService.requireRoles("CUSTOMER_CREATE", "ADMIN", "MANAGER", "SALESPERSON");

        String cleanDoc = sanitizeDocument(cpfCnpj);
        validateCustomerFields(name, cleanDoc);
        String cleanEmail = (email == null || email.isBlank()) ? null : email.trim();

        try {
            int id = customerDAO.insert(name.trim(), cleanDoc, cleanEmail);
            LogManager.logOperation(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "CUSTOMER_CREATE",
                    "SUCCESS",
                    "Cliente #" + id + " cadastrado: " + name.trim()
            );
            return id;
        } catch (SQLException e) {
            BusinessException translated = SqlExceptionTranslator.translate(e);
            logError("CUSTOMER_CREATE", translated);
            throw translated;
        }
    }

    public void update(int idCustomer, String name, String cpfCnpj, String email) throws BusinessException {
        AuthService.requireRoles("CUSTOMER_UPDATE", "ADMIN", "MANAGER", "SALESPERSON");

        findById(idCustomer); // Garante CustomerNotFoundException se não existir
        String cleanDoc = sanitizeDocument(cpfCnpj);
        validateCustomerFields(name, cleanDoc);
        String cleanEmail = (email == null || email.isBlank()) ? null : email.trim();

        try {
            customerDAO.update(idCustomer, name.trim(), cleanDoc, cleanEmail);
            LogManager.logOperation(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "CUSTOMER_UPDATE",
                    "SUCCESS",
                    "Cliente #" + idCustomer + " atualizado."
            );
        } catch (SQLException e) {
            BusinessException translated = SqlExceptionTranslator.translate(e);
            logError("CUSTOMER_UPDATE", translated);
            throw translated;
        }
    }

    public void delete(int idCustomer) throws BusinessException {
        AuthService.requireRoles("CUSTOMER_DELETE", "ADMIN");

        findById(idCustomer);
        try {
            customerDAO.delete(idCustomer);
            LogManager.logOperation(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "CUSTOMER_DELETE",
                    "SUCCESS",
                    "Cliente #" + idCustomer + " excluído."
            );
        } catch (SQLException e) {
            BusinessException translated = SqlExceptionTranslator.translate(e);
            logError("CUSTOMER_DELETE", translated);
            throw translated;
        }
    }

    private String sanitizeDocument(String doc) {
        return doc == null ? "" : doc.replaceAll("[^0-9A-Za-z]", "").trim();
    }

    private void validateCustomerFields(String name, String cleanDoc) throws OperationNotAllowedException {
        if (name == null || name.isBlank()) {
            throw new OperationNotAllowedException("O nome do cliente é obrigatório.");
        }
        if (cleanDoc.length() != 11 && cleanDoc.length() != 14) {
            throw new OperationNotAllowedException("Informe um CPF (11 caracteres) ou CNPJ (14 caracteres) válido.");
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