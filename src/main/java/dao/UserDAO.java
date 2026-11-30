package dao;

import config.ConnectionFactory;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/*
* Gerencia employee, user e user_role,
* usando transações atômicas ao criar conta + vincular perfil
* e ao trocar o perfil de um usuário.
* */
public class UserDAO {

    public record EmployeeUserRow(
            int idEmployee,
            String employeeName,
            String cpf,
            String email,
            String position,
            Date hireDate,
            boolean employeeActive,
            Integer idUser,
            String username,
            Boolean userActive,
            String roleName,
            Timestamp lastLogin
    ) {}

    public List<EmployeeUserRow> listEmployeesWithUsers() throws SQLException {
        String sql = """
                SELECT
                    e.id_employee,
                    e.name AS employee_name,
                    e.cpf,
                    e.email,
                    e.position,
                    e.hire_date,
                    e.is_active AS employee_active,
                    u.id_user,
                    u.username,
                    u.is_active AS user_active,
                    r.name AS role_name,
                    u.last_login
                FROM employee e
                LEFT JOIN user u ON u.employee_id = e.id_employee
                LEFT JOIN user_role ur ON ur.user_id = u.id_user
                LEFT JOIN role r ON r.id_role = ur.role_id
                ORDER BY e.id_employee
                """;

        List<EmployeeUserRow> list = new ArrayList<>();
        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                Integer idUser = rs.getObject("id_user") != null ? rs.getInt("id_user") : null;
                Boolean userActive = rs.getObject("user_active") != null ? rs.getBoolean("user_active") : null;
                list.add(new EmployeeUserRow(
                        rs.getInt("id_employee"),
                        rs.getString("employee_name"),
                        rs.getString("cpf"),
                        rs.getString("email"),
                        rs.getString("position"),
                        rs.getDate("hire_date"),
                        rs.getBoolean("employee_active"),
                        idUser,
                        rs.getString("username"),
                        userActive,
                        rs.getString("role_name"),
                        rs.getTimestamp("last_login")
                ));
            }
        }
        return list;
    }

    public boolean employeeExists(int employeeId) throws SQLException {
        String sql = "SELECT 1 FROM employee WHERE id_employee = ?";
        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, employeeId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    public Boolean findEmployeeActive(int employeeId) throws SQLException {
        String sql = "SELECT is_active FROM employee WHERE id_employee = ?";
        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, employeeId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getBoolean("is_active") : null;
            }
        }
    }

    public Boolean findUserActive(int userId) throws SQLException {
        String sql = "SELECT is_active FROM user WHERE id_user = ?";
        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getBoolean("is_active") : null;
            }
        }
    }

    public int insertEmployee(String name, String cpf, String email, String position, LocalDate hireDate) throws SQLException {
        String sql = "INSERT INTO employee (name, cpf, email, position, hire_date) VALUES (?, ?, ?, ?, ?)";

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            stmt.setString(1, name);
            stmt.setString(2, cpf);
            if (email != null && !email.isBlank()) {
                stmt.setString(3, email);
            } else {
                stmt.setNull(3, Types.VARCHAR);
            }
            stmt.setString(4, position);
            stmt.setDate(5, Date.valueOf(hireDate));
            stmt.executeUpdate();

            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
        }
        throw new SQLException("Não foi possível obter o ID do funcionário cadastrado.");
    }

    public void setEmployeeActive(int employeeId, boolean active) throws SQLException {
        String sql = "UPDATE employee SET is_active = ? WHERE id_employee = ?";
        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setBoolean(1, active);
            stmt.setInt(2, employeeId);
            stmt.executeUpdate();
        }
    }

    // Cria conta em user e vincula à role em user_role dentro de uma única transação
    public int createUserWithRole(int employeeId, String username, String passwordHash, String roleName) throws SQLException {
        String insertUserSql = "INSERT INTO user (employee_id, username, password_hash) VALUES (?, ?, ?)";
        String findRoleSql = "SELECT id_role FROM role WHERE name = ?";
        String insertUserRoleSql = "INSERT INTO user_role (user_id, role_id) VALUES (?, ?)";

        try (Connection conn = ConnectionFactory.getSessionConnection()) {
            conn.setAutoCommit(false);
            try {
                int roleId;
                try (PreparedStatement roleStmt = conn.prepareStatement(findRoleSql)) {
                    roleStmt.setString(1, roleName);
                    try (ResultSet rs = roleStmt.executeQuery()) {
                        if (!rs.next()) {
                            throw new SQLException("Perfil (role) não encontrado no banco: " + roleName);
                        }
                        roleId = rs.getInt("id_role");
                    }
                }

                int userId;
                try (PreparedStatement userStmt = conn.prepareStatement(insertUserSql, Statement.RETURN_GENERATED_KEYS)) {
                    userStmt.setInt(1, employeeId);
                    userStmt.setString(2, username);
                    userStmt.setString(3, passwordHash);
                    userStmt.executeUpdate();

                    try (ResultSet keys = userStmt.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("Não foi possível obter o ID do usuário criado.");
                        }
                        userId = keys.getInt(1);
                    }
                }

                try (PreparedStatement urStmt = conn.prepareStatement(insertUserRoleSql)) {
                    urStmt.setInt(1, userId);
                    urStmt.setInt(2, roleId);
                    urStmt.executeUpdate();
                }

                conn.commit();
                return userId;

            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    public void updateUserRole(int userId, String roleName) throws SQLException {
        String findRoleSql = "SELECT id_role FROM role WHERE name = ?";
        String deleteSql = "DELETE FROM user_role WHERE user_id = ?";
        String insertSql = "INSERT INTO user_role (user_id, role_id) VALUES (?, ?)";

        try (Connection conn = ConnectionFactory.getSessionConnection()) {
            conn.setAutoCommit(false);
            try {
                int roleId;
                try (PreparedStatement roleStmt = conn.prepareStatement(findRoleSql)) {
                    roleStmt.setString(1, roleName);
                    try (ResultSet rs = roleStmt.executeQuery()) {
                        if (!rs.next()) {
                            throw new SQLException("Perfil (role) não encontrado: " + roleName);
                        }
                        roleId = rs.getInt("id_role");
                    }
                }

                try (PreparedStatement delStmt = conn.prepareStatement(deleteSql)) {
                    delStmt.setInt(1, userId);
                    delStmt.executeUpdate();
                }

                try (PreparedStatement insStmt = conn.prepareStatement(insertSql)) {
                    insStmt.setInt(1, userId);
                    insStmt.setInt(2, roleId);
                    insStmt.executeUpdate();
                }

                conn.commit();

            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    public void updateUserPassword(int userId, String newPasswordHash) throws SQLException {
        String sql = "UPDATE user SET password_hash = ? WHERE id_user = ?";
        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, newPasswordHash);
            stmt.setInt(2, userId);
            stmt.executeUpdate();
        }
    }

    public void setUserActive(int userId, boolean active) throws SQLException {
        String sql = "UPDATE user SET is_active = ? WHERE id_user = ?";
        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setBoolean(1, active);
            stmt.setInt(2, userId);
            stmt.executeUpdate();
        }
    }
}