package service;

import config.SessionContext;
import dao.AuthDAO;
import exception.AccessDeniedException;
import exception.BusinessException;
import exception.UserNotFoundException;
import model.AuthenticatedUser;
import util.LogManager;
import util.PasswordUtil;
import util.SqlExceptionTranslator;

import java.sql.SQLException;

/*
* Centraliza as regras de login/logout,
* valida o hash BCrypt,
* registra cada sucesso ou falha no LogManager (access_log + logs/sbdge.log)
* e inicia/encerra a SessionContext.
* */
public class AuthService {

    private final AuthDAO authDAO = new AuthDAO();

    public String login(String username, String plainPassword) throws BusinessException {
        if (username == null || username.isBlank() || plainPassword == null || plainPassword.isBlank()) {
            LogManager.logAccess(null, username, "FAILED_ATTEMPT", "CREDENCIAIS_VAZIAS");
            throw new AccessDeniedException("Usuário e senha são obrigatórios.");
        }

        try {
            AuthenticatedUser user = authDAO.findByUsername(username.trim());

            if (user == null) {
                LogManager.logAccess(null, username.trim(), "FAILED_ATTEMPT", "USUARIO_NAO_ENCONTRADO");
                throw new UserNotFoundException("Usuário não encontrado: " + username.trim());
            }

            if (!user.isUserActive() || !user.isEmployeeActive()) {
                LogManager.logAccess(user.getUserId(), user.getUsername(), "FAILED_ATTEMPT", "CONTA_INATIVA");
                throw new AccessDeniedException("Conta ou funcionário inativo. Procure um administrador.");
            }

            if (!PasswordUtil.verifyPassword(plainPassword, user.getPasswordHash())) {
                LogManager.logAccess(user.getUserId(), user.getUsername(), "FAILED_ATTEMPT", "SENHA_INCORRETA");
                throw new AccessDeniedException("Senha incorreta.");
            }

            if (user.getRoleName() == null || user.getRoleName().isBlank()) {
                LogManager.logAccess(user.getUserId(), user.getUsername(), "FAILED_ATTEMPT", "SEM_PERFIL_ATRIBUIDO");
                throw new AccessDeniedException("Usuário não possui perfil (role) associado.");
            }

            // Inicia a sessão com o perfil do usuário e atualiza o último acesso
            SessionContext.startSession(
                    user.getUserId(),
                    user.getEmployeeId(),
                    user.getUsername(),
                    user.getEmployeeName(),
                    user.getRoleName()
            );

            authDAO.updateLastLogin(user.getUserId());

            // Testa imediatamente a conexão real do MariaDB com a role do usuário
            String dbSessionInfo = authDAO.getActiveDatabaseSessionInfo();

            LogManager.logAccess(user.getUserId(), user.getUsername(), "LOGIN", null);
            return dbSessionInfo;

        } catch (SQLException e) {
            SessionContext.clearSession();
            throw SqlExceptionTranslator.translate(e);
        }
    }

    public void logout() {
        if (SessionContext.isAuthenticated()) {
            LogManager.logAccess(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "LOGOUT",
                    null
            );
            SessionContext.clearSession();
        }
    }

    // Validação de permissão na camada de aplicação (primeira barreira antes do SGBD)
    public static void requireRoles(String operationName, String... allowedRoles) throws AccessDeniedException {
        String currentRole = SessionContext.getRoleName();
        for (String role : allowedRoles) {
            if (role.equals(currentRole)) {
                return;
            }
        }

        LogManager.logOperation(
                SessionContext.getUserId(),
                SessionContext.getUsername(),
                operationName,
                "PERMISSION_DENIED",
                "Perfil " + currentRole + " tentou executar operação restrita: " + operationName
        );
        throw new AccessDeniedException("Acesso negado: seu perfil (" + currentRole + ") não tem permissão para esta operação.");
    }
}