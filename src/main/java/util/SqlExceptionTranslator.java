package util;

import exception.AccessDeniedException;
import exception.BusinessException;
import exception.CustomerNotFoundException;
import exception.InsufficientStockException;
import exception.InvalidPaymentException;
import exception.OperationNotAllowedException;
import exception.ProductNotFoundException;

import java.sql.SQLException;

/*
* Esta classe faz a ponte entre o MariaDB e o Java:
* ela intercepta os erros das procedures (SIGNAL SQLSTATE '45000')
* e os bloqueios reais das roles (ERROR 1142 / 1370),
* convertendo cada um na exceção de domínio correspondente
* */
public class SqlExceptionTranslator {

    public static BusinessException translate(SQLException e) {
        int errorCode = e.getErrorCode();
        String sqlState = e.getSQLState() != null ? e.getSQLState() : "";
        String message = e.getMessage() != null ? e.getMessage() : "Erro inesperado no banco de dados.";

        // Códigos de permissão negada no MariaDB (DCL - GRANT / REVOKE)
        if (errorCode == 1142 || errorCode == 1143 || errorCode == 1370 || errorCode == 1044) {
            return new AccessDeniedException("Acesso negado pelo banco de dados: seu perfil não tem permissão para esta operação.");
        }

        // Violação de chave única (UNIQUE: CPF, CNPJ, SKU, e-mail, username)
        if (errorCode == 1062) {
            return new OperationNotAllowedException("Já existe um registro cadastrado com este identificador único (CPF, CNPJ, SKU, e-mail ou usuário).");
        }

        // Violação de FK com ON DELETE RESTRICT
        if (errorCode == 1451) {
            return new OperationNotAllowedException("Não é possível excluir este registro porque existem outros dados vinculados a ele.");
        }

        // Erros de regra de negócio disparados pelas Stored Procedures (SIGNAL SQLSTATE '45000')
        if ("45000".equals(sqlState)) {
            String lower = message.toLowerCase();

            if (lower.contains("estoque insuficiente")) {
                return new InsufficientStockException(message);
            }
            if (lower.contains("produto não encontrado") || lower.contains("produto nao encontrado")) {
                return new ProductNotFoundException(message);
            }
            if (lower.contains("pagamento") || lower.contains("valor total pago")) {
                return new InvalidPaymentException(message);
            }
            if (lower.contains("cliente")) {
                return new CustomerNotFoundException(message);
            }
            return new OperationNotAllowedException(message);
        }

        return new BusinessException("Erro ao executar operação no banco: " + message, e);
    }
}