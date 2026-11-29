package util;

import exception.CancelOperationException;

import java.io.Console;
import java.math.BigDecimal;
import java.util.Scanner;

/*
* Padroniza a leitura de dados no terminal
* sem o clássico bug do Scanner.nextInt() pulando linhas,
* e já prepara os helpers que todos os menus vão usar.
* */
public class ConsoleUtil {

    private static final Scanner SCANNER = new Scanner(System.in);

    public static void printHeader(String title) {
        System.out.println("\n==================================================");
        System.out.printf("  %s%n", title);
        System.out.println("==================================================");
    }

    public static void printDivider() {
        System.out.println("--------------------------------------------------");
    }

    private static void checkCancel(String input) {
        if ("sair".equalsIgnoreCase(input)) {
            throw new CancelOperationException();
        }
    }

    public static String readString(String prompt) {
        System.out.print(prompt);
        String value = SCANNER.nextLine().trim();
        checkCancel(value);
        return value;
    }

    public static String readRequiredString(String prompt) {
        while (true) {
            String value = readString(prompt);
            if (!value.isBlank()) {
                return value;
            }
            System.out.println("Campo obrigatório. Tente novamente (ou digite 'sair' para voltar).");
        }
    }

    // Oculta a senha em terminal real; no console do IntelliJ faz fallback para Scanner
    public static String readPassword(String prompt) {
        Console console = System.console();
        String value;
        if (console != null) {
            char[] chars = console.readPassword(prompt);
            value = chars != null ? new String(chars) : "";
        } else {
            System.out.print(prompt);
            value = SCANNER.nextLine();
        }
        checkCancel(value.trim());
        return value;
    }

    public static int readInt(String prompt) {
        while (true) {
            System.out.print(prompt);
            String input = SCANNER.nextLine().trim();
            checkCancel(input);
            try {
                return Integer.parseInt(input);
            } catch (NumberFormatException e) {
                System.out.println("Valor inválido. Digite um número inteiro (ou 'sair' para voltar).");
            }
        }
    }

    public static Integer readOptionalInt(String prompt) {
        while (true) {
            System.out.print(prompt);
            String input = SCANNER.nextLine().trim();
            if (input.isBlank()) {
                return null;
            }
            checkCancel(input);
            try {
                return Integer.parseInt(input);
            } catch (NumberFormatException e) {
                System.out.println("Valor inválido. Digite um número inteiro, deixe em branco ou digite 'sair' para voltar.");
            }
        }
    }

    public static BigDecimal readBigDecimal(String prompt) {
        while (true) {
            System.out.print(prompt);
            String input = SCANNER.nextLine().trim().replace(",", ".");
            checkCancel(input);
            try {
                return new BigDecimal(input);
            } catch (NumberFormatException e) {
                System.out.println("Valor numérico inválido. Exemplo: 150.50 (ou digite 'sair' para voltar).");
            }
        }
    }

    // Lê a opção de um menu; se o usuário digitar 'sair', retorna 0 (Voltar / Logout)
    public static int readMenuOption(String prompt) {
        try {
            return readInt(prompt);
        } catch (CancelOperationException e) {
            return 0;
        }
    }

    // Executa uma ação de menu e, se o usuário digitar 'sair' em qualquer campo, volta ao menu anterior
    public static void runCancellable(Runnable action) {
        try {
            action.run();
        } catch (CancelOperationException e) {
            System.out.println("\nOperação cancelada. Voltando ao menu anterior...");
        }
    }

    public static void pause() {
        System.out.print("\nPressione ENTER para continuar...");
        SCANNER.nextLine();
    }
}