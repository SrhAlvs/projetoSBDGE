package service;

import config.SessionContext;
import dao.UserDAO;
import exception.AccessDeniedException;
import exception.BusinessException;
import exception.OperationNotAllowedException;
import exception.UserNotFoundException;
import util.LogManager;
import util.PasswordUtil;
import util.SqlExceptionTranslator;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/*
* Restringe gestão de funcionários e usuários ao perfil ADMIN,
* gera hash BCrypt para todas as senhas novas ou redefinidas,
* impede o administrador de desativar a própria conta logada
* e grava os eventos no LogManager.
* */
public class UserService {

    private final UserDAO userDAO = new UserDAO();

    public List<UserDAO.EmployeeUserRow> listEmployeesWithUsers() throws BusinessException {
        AuthService.requireRoles("USER_LIST", "ADMIN");
        try {
            return userDAO.listEmployeesWithUsers();
        } catch (SQLException e) {
            throw SqlExceptionTranslator.translate(e);
        }
    }

    public int createEmployee(String name, String cpf, String email, String position, LocalDate hireDate) throws BusinessException {
        AuthService.requireRoles("EMPLOYEE_CREATE", "ADMIN");

        String cleanCpf = cpf == null ? "" : cpf.replaceAll("[^0-9]", "").trim();
        if (name == null || name.isBlank()) {
            throw new OperationNotAllowedException("O nome do funcionário é obrigatório.");
        }
        if (cleanCpf.length() != 11) {
            throw new OperationNotAllowedException("Informe um CPF válido com 11 dígitos.");
        }
        if (hireDate == null) {
            throw new OperationNotAllowedException("A data de admissão é obrigatória.");
        }

        String cleanEmail = (email == null || email.isBlank()) ? null : email.trim();

        try {
            int id = userDAO.insertEmployee(name.trim(), cleanCpf, cleanEmail, position, hireDate);
            LogManager.logOperation(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "EMPLOYEE_CREATE",
                    "SUCCESS",
                    "Funcionário #" + id + " cadastrado: " + name.trim() + " (" + position + ")"
            );
            return id;
        } catch (SQLException e) {
            BusinessException translated = SqlExceptionTranslator.translate(e);
            logError("EMPLOYEE_CREATE", translated);
            throw translated;
        }
    }

    public int createUser(int employeeId, String username, String plainPassword, String roleName) throws BusinessException {
        AuthService.requireRoles("USER_CREATE", "ADMIN");

        if (username == null || username.isBlank() || username.contains(" ")) {
            throw new OperationNotAllowedException("O login (username) é obrigatório e não pode conter espaços.");
        }
        if (plainPassword == null || plainPassword.length() < 6) {
            throw new OperationNotAllowedException("A senha deve ter pelo menos 6 caracteres.");
        }

        try {
            if (!userDAO.employeeExists(employeeId)) {
                throw new OperationNotAllowedException("Funcionário não encontrado com ID: " + employeeId);
            }

            String hash = PasswordUtil.hashPassword(plainPassword);
            int userId = userDAO.createUserWithRole(employeeId, username.trim().toLowerCase(), hash, roleName);

            LogManager.logOperation(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "USER_CREATE",
                    "SUCCESS",
                    "Usuário #" + userId + " (" + username.trim().toLowerCase() + ") criado com perfil " + roleName
            );
            return userId;

        } catch (SQLException e) {
            BusinessException translated = SqlExceptionTranslator.translate(e);
            logError("USER_CREATE", translated);
            throw translated;
        }
    }

    public void changeUserRole(int userId, String newRoleName) throws BusinessException {
        AuthService.requireRoles("USER_ROLE_UPDATE", "ADMIN");

        try {
            if (userDAO.findUserActive(userId) == null) {
                throw new UserNotFoundException("Usuário não encontrado com ID: " + userId);
            }
            if (userId == SessionContext.getUserId() && !"ADMIN".equals(newRoleName)) {
                throw new OperationNotAllowedException("Você não pode remover o perfil ADMIN da própria conta em uso.");
            }

            userDAO.updateUserRole(userId, newRoleName);
            LogManager.logOperation(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "USER_ROLE_UPDATE",
                    "SUCCESS",
                    "Perfil do usuário #" + userId + " alterado para " + newRoleName
            );
        } catch (SQLException e) {
            BusinessException translated = SqlExceptionTranslator.translate(e);
            logError("USER_ROLE_UPDATE", translated);
            throw translated;
        }
    }

    public void resetUserPassword(int userId, String newPlainPassword) throws BusinessException {
        AuthService.requireRoles("USER_PASSWORD_RESET", "ADMIN");

        if (newPlainPassword == null || newPlainPassword.length() < 6) {
            throw new OperationNotAllowedException("A nova senha deve ter pelo menos 6 caracteres.");
        }

        try {
            if (userDAO.findUserActive(userId) == null) {
                throw new UserNotFoundException("Usuário não encontrado com ID: " + userId);
            }

            String hash = PasswordUtil.hashPassword(newPlainPassword);
            userDAO.updateUserPassword(userId, hash);

            LogManager.logOperation(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "USER_PASSWORD_RESET",
                    "SUCCESS",
                    "Senha do usuário #" + userId + " redefinida com novo hash BCrypt."
            );
        } catch (SQLException e) {
            BusinessException translated = SqlExceptionTranslator.translate(e);
            logError("USER_PASSWORD_RESET", translated);
            throw translated;
        }
    }

    public void toggleUserActive(int userId) throws BusinessException {
        AuthService.requireRoles("USER_STATUS_UPDATE", "ADMIN");

        if (userId == SessionContext.getUserId()) {
            throw new OperationNotAllowedException("Você não pode desativar a própria conta enquanto está logado.");
        }

        try {
            Boolean current = userDAO.findUserActive(userId);
            if (current == null) {
                throw new UserNotFoundException("Usuário não encontrado com ID: " + userId);
            }

            boolean newStatus = !current;
            userDAO.setUserActive(userId, newStatus);

            LogManager.logOperation(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "USER_STATUS_UPDATE",
                    "SUCCESS",
                    "Conta de usuário #" + userId + (newStatus ? " ativada." : " desativada.")
            );
        } catch (SQLException e) {
            BusinessException translated = SqlExceptionTranslator.translate(e);
            logError("USER_STATUS_UPDATE", translated);
            throw translated;
        }
    }

    public void toggleEmployeeActive(int employeeId) throws BusinessException {
        AuthService.requireRoles("EMPLOYEE_STATUS_UPDATE", "ADMIN");

        if (employeeId == SessionContext.getEmployeeId()) {
            throw new OperationNotAllowedException("Você não pode desativar o próprio cadastro de funcionário enquanto está logado.");
        }

        try {
            Boolean current = userDAO.findEmployeeActive(employeeId);
            if (current == null) {
                throw new OperationNotAllowedException("Funcionário não encontrado com ID: " + employeeId);
            }

            boolean newStatus = !current;
            userDAO.setEmployeeActive(employeeId, newStatus);

            LogManager.logOperation(
                    SessionContext.getUserId(),
                    SessionContext.getUsername(),
                    "EMPLOYEE_STATUS_UPDATE",
                    "SUCCESS",
                    "Funcionário #" + employeeId + (newStatus ? " ativado." : " desativado.")
            );
        } catch (SQLException e) {
            BusinessException translated = SqlExceptionTranslator.translate(e);
            logError("EMPLOYEE_STATUS_UPDATE", translated);
            throw translated;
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