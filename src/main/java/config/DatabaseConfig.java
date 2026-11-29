package config;

import java.util.HashMap;
import java.util.Map;

/*
* Centraliza a URL do banco
* e mapeia cada role da aplicação para o respectivo usuário/senha real do roles.sql,
* garantindo autorização no SGBD e não apenas no menu Java
* */
public class DatabaseConfig {

    public static final String URL = "jdbc:mariadb://localhost:3306/projetoSBDGE";

    // credenciais usadas apenas no momento do login (para consultar user, role e gravar access_log)
    public static final String AUTH_USER = "sbdge_admin";
    public static final String AUTH_PASSWORD = "Admin@2026";

    private static final Map<String, String[]> ROLE_CREDENTIALS = new HashMap<>();

    static {
        ROLE_CREDENTIALS.put("ADMIN", new String[]{"sbdge_admin", "Admin@2026"});
        ROLE_CREDENTIALS.put("MANAGER", new String[]{"sbdge_manager", "Manager@2026"});
        ROLE_CREDENTIALS.put("SALESPERSON", new String[]{"sbdge_salesperson", "Salesperson@2026"});
        ROLE_CREDENTIALS.put("STOCK_CLERK", new String[]{"sbdge_stock_clerk", "StockClerk@2026"});
        ROLE_CREDENTIALS.put("VIEWER", new String[]{"sbdge_viewer", "Viewer@2026"});
    }

    public static String[] getCredentialsForRole(String roleName) {
        String[] credentials = ROLE_CREDENTIALS.get(roleName);
        if (credentials == null) {
            throw new IllegalArgumentException("Perfil sem credencial configurada no banco: " + roleName);
        }
        return credentials;
    }
}