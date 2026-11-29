package util;

import config.ConnectionFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/*
* Grava os eventos no formato estruturado exigido nos slides
* (data/hora, tipo do evento e campos chave=valor)
* dentro do arquivo logs/sbdge.log e,
* ao mesmo tempo, persiste nas tabelas access_log e operation_log do MariaDB.
*
* Um detalhe importante: o LogManager abre uma conexão própria via ConnectionFactory.getAuthConnection().
* Isso garante que registros de tentativa de login falha (FAILED_ATTEMPT), ROLLBACK ou PERMISSION_DENIED
* sejam sempre salvos no banco, mesmo antes do usuário estar logado ou quando a transação principal foi revertida.
* */
public class LogManager {

    private static final Path LOG_DIR = Paths.get("logs");
    private static final Path LOG_FILE = LOG_DIR.resolve("sbdge.log");
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // Registra eventos de autenticação em logs/sbdge.log e na tabela access_log
    // event deve ser: LOGIN, LOGOUT ou FAILED_ATTEMPT
    public static void logAccess(Integer userId, String providedUsername, String event, String reason) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("usuario", providedUsername != null ? providedUsername : "DESCONHECIDO");
        fields.put("resultado", "FAILED_ATTEMPT".equals(event) ? "FALHA" : "SUCESSO");
        if (reason != null && !reason.isBlank()) {
            fields.put("motivo", reason);
        }

        writeToFile(event, fields);

        String sql = "INSERT INTO access_log (user_id, provided_username, event) VALUES (?, ?, ?)";
        try (Connection conn = ConnectionFactory.getAuthConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            if (userId != null) {
                stmt.setInt(1, userId);
            } else {
                stmt.setNull(1, Types.INTEGER);
            }
            stmt.setString(2, providedUsername != null ? providedUsername : "UNKNOWN");
            stmt.setString(3, event);
            stmt.executeUpdate();

        } catch (SQLException e) {
            System.err.println("[AVISO] Falha ao gravar access_log no banco: " + e.getMessage());
        }
    }

    // Registra operações do sistema em logs/sbdge.log e na tabela operation_log
    // result deve ser: SUCCESS, ERROR, ROLLBACK ou PERMISSION_DENIED
    public static void logOperation(
            Integer userId,
            String username,
            String operation,
            String result,
            String description,
            Map<String, String> extraFields
    ) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("usuario", username != null ? username : "SYSTEM");
        fields.put("operacao", operation);
        fields.put("resultado", result);
        if (extraFields != null) {
            fields.putAll(extraFields);
        }
        if (description != null && !description.isBlank()) {
            fields.put("descricao", description);
        }

        String header = "PERMISSION_DENIED".equals(result) ? "PERMISSAO_NEGADA" : operation;
        writeToFile(header, fields);

        String sql = "INSERT INTO operation_log (user_id, operation, description, result) VALUES (?, ?, ?, ?)";
        try (Connection conn = ConnectionFactory.getAuthConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            if (userId != null) {
                stmt.setInt(1, userId);
            } else {
                stmt.setNull(1, Types.INTEGER);
            }
            stmt.setString(2, operation);
            stmt.setString(3, description);
            stmt.setString(4, result);
            stmt.executeUpdate();

        } catch (SQLException e) {
            System.err.println("[AVISO] Falha ao gravar operation_log no banco: " + e.getMessage());
        }
    }

    // Sobrecarga prática quando não há campos extras
    public static void logOperation(
            Integer userId,
            String username,
            String operation,
            String result,
            String description
    ) {
        logOperation(userId, username, operation, result, description, null);
    }

    // Escreve o bloco formatado em logs/sbdge.log (criando a pasta automaticamente)
    private static void writeToFile(String eventTitle, Map<String, String> fields) {
        StringBuilder sb = new StringBuilder();
        sb.append(LocalDateTime.now().format(FORMATTER)).append(System.lineSeparator());
        sb.append(eventTitle).append(System.lineSeparator());

        for (Map.Entry<String, String> entry : fields.entrySet()) {
            sb.append(entry.getKey()).append("=").append(entry.getValue()).append(System.lineSeparator());
        }
        sb.append(System.lineSeparator());

        try {
            Files.createDirectories(LOG_DIR);
            Files.writeString(
                    LOG_FILE,
                    sb.toString(),
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND
            );
        } catch (IOException e) {
            System.err.println("[AVISO] Falha ao gravar arquivo de log em " + LOG_FILE + ": " + e.getMessage());
        }
    }
}