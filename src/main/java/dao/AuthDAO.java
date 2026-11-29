package dao;

import config.ConnectionFactory;
import model.AuthenticatedUser;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/*
* Consulta o usuário com funcionário e perfil via ConnectionFactory.getAuthConnection(),
* atualiza last_login e confirma a role ativa no MariaDB
* usando ConnectionFactory.getSessionConnection().
* */
public class AuthDAO {

    public AuthenticatedUser findByUsername(String username) throws SQLException {
        String sql = """
                SELECT
                    u.id_user,
                    u.employee_id,
                    u.username,
                    u.password_hash,
                    u.is_active AS user_active,
                    e.is_active AS employee_active,
                    e.name AS employee_name,
                    r.name AS role_name
                FROM user u
                INNER JOIN employee e ON e.id_employee = u.employee_id
                LEFT JOIN user_role ur ON ur.user_id = u.id_user
                LEFT JOIN role r ON r.id_role = ur.role_id
                WHERE u.username = ?
                LIMIT 1
                """;

        try (Connection conn = ConnectionFactory.getAuthConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, username);

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return new AuthenticatedUser(
                            rs.getInt("id_user"),
                            rs.getInt("employee_id"),
                            rs.getString("username"),
                            rs.getString("password_hash"),
                            rs.getBoolean("user_active"),
                            rs.getBoolean("employee_active"),
                            rs.getString("employee_name"),
                            rs.getString("role_name")
                    );
                }
            }
        }
        return null;
    }

    public void updateLastLogin(int userId) throws SQLException {
        String sql = "UPDATE user SET last_login = NOW() WHERE id_user = ?";

        try (Connection conn = ConnectionFactory.getAuthConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, userId);
            stmt.executeUpdate();
        }
    }

    // Valida e retorna o usuário e a role reais ativos na conexão MariaDB da sessão
    public String getActiveDatabaseSessionInfo() throws SQLException {
        String sql = "SELECT CURRENT_USER() AS db_user, CURRENT_ROLE() AS db_role";

        try (Connection conn = ConnectionFactory.getSessionConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            if (rs.next()) {
                return rs.getString("db_user") + " | Role SGBD: " + rs.getString("db_role");
            }
        }
        return "Sessão indisponível";
    }
}