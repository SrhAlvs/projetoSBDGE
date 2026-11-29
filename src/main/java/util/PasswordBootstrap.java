package util;

import config.ConnectionFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

/*
* testa a conexão com o MariaDB
* e atualiza os 5 usuários do seed.sql com hashes BCrypt reais
* */
public class PasswordBootstrap {

    public static void main(String[] args) {
        // Senhas iniciais de teste (fáceis de lembrar na apresentação)
        Map<String, String> initialPasswords = new LinkedHashMap<>();
        initialPasswords.put("admin", "admin123");
        initialPasswords.put("fernanda", "gerente123");
        initialPasswords.put("joao", "vendedor123");
        initialPasswords.put("mariana", "estoque123");
        initialPasswords.put("rafael", "consulta123");

        String sql = "UPDATE user SET password_hash = ? WHERE username = ?";

        try (Connection conn = ConnectionFactory.getAuthConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            for (Map.Entry<String, String> entry : initialPasswords.entrySet()) {
                String username = entry.getKey();
                String hash = PasswordUtil.hashPassword(entry.getValue());

                stmt.setString(1, hash);
                stmt.setString(2, username);

                int updated = stmt.executeUpdate();
                System.out.println("Usuário '" + username + "' atualizado: " + (updated > 0 ? "OK" : "NÃO ENCONTRADO"));
            }

            System.out.println("\nConexão JDBC e hashes BCrypt validados com sucesso!");

        } catch (SQLException e) {
            System.err.println("Erro ao conectar ou atualizar senhas: " + e.getMessage());
            e.printStackTrace();
        }
    }
}