package util;

import org.mindrot.jbcrypt.BCrypt;

/*
* Encapsula a biblioteca jBCrypt para gerar e validar hashes
* sem nunca salvar senhas em texto puro
* */
public class PasswordUtil {

    // Gera um hash BCrypt seguro (custo 10)
    public static String hashPassword(String plainPassword) {
        return BCrypt.hashpw(plainPassword, BCrypt.gensalt(10));
    }

    // Compara a senha digitada no login com o hash salvo no banco
    public static boolean verifyPassword(String plainPassword, String passwordHash) {
        if (plainPassword == null || passwordHash == null || !passwordHash.startsWith("$2")) {
            return false;
        }
        return BCrypt.checkpw(plainPassword, passwordHash);
    }
}