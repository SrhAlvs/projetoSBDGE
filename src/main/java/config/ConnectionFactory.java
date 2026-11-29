package config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/*
* Abre a conexão JDBC certa para cada momento
* e já define automaticamente a variável de sessão @current_user_id no MariaDB,
* para que as triggers de auditoria sempre saibam qual usuário executou a operação.
* */
public class ConnectionFactory {

    // Usada antes do login (autenticação) e em rotinas administrativas internas
    public static Connection getAuthConnection() throws SQLException {
        return DriverManager.getConnection(
                DatabaseConfig.URL,
                DatabaseConfig.AUTH_USER,
                DatabaseConfig.AUTH_PASSWORD
        );
    }

    // Usada em todas as operações após o login: conecta com o usuário MariaDB da role logada
    public static Connection getSessionConnection() throws SQLException {
        if (!SessionContext.isAuthenticated()) {
            throw new IllegalStateException("Nenhum usuário autenticado na sessão.");
        }

        String[] credentials = DatabaseConfig.getCredentialsForRole(SessionContext.getRoleName());
        Connection connection = DriverManager.getConnection(
                DatabaseConfig.URL,
                credentials[0],
                credentials[1]
        );

        // Define @current_user_id na conexão para as triggers de auditoria (audit_log)
        try (PreparedStatement stmt = connection.prepareStatement("SET @current_user_id = ?")) {
            stmt.setInt(1, SessionContext.getUserId());
            stmt.execute();
        }

        return connection;
    }
}