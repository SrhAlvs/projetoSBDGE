package ui;

import dao.UserDAO;
import exception.BusinessException;
import service.UserService;
import util.ConsoleUtil;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

public class UserMenu {

    private static final UserService userService = new UserService();

    public static void showMenu() {
        boolean back = false;
        while (!back) {
            ConsoleUtil.printHeader("GESTÃO DE USUÁRIOS E FUNCIONÁRIOS");
            System.out.println("[1] Listar Funcionários e Contas de Acesso");
            System.out.println("[2] Cadastrar Funcionário");
            System.out.println("[3] Criar Conta de Usuário (BCrypt + Perfil)");
            System.out.println("[4] Alterar Perfil (Role) de um Usuário");
            System.out.println("[5] Redefinir Senha de um Usuário");
            System.out.println("[6] Ativar / Desativar Conta de Usuário");
            System.out.println("[7] Ativar / Desativar Funcionário");
            System.out.println("[0] Voltar");

            int option = ConsoleUtil.readMenuOption("\nEscolha uma opção: ");
            if (option == 0) {
                back = true;
                continue;
            }

            ConsoleUtil.runCancellable(() -> {
                switch (option) {
                    case 1 -> { listEmployeesAndUsers(); ConsoleUtil.pause(); }
                    case 2 -> createEmployeeFlow();
                    case 3 -> createUserFlow();
                    case 4 -> changeUserRoleFlow();
                    case 5 -> resetPasswordFlow();
                    case 6 -> toggleUserActiveFlow();
                    case 7 -> toggleEmployeeActiveFlow();
                    default -> System.out.println("Opção inválida.");
                }
            });
        }
    }

    private static void listEmployeesAndUsers() {
        ConsoleUtil.printHeader("FUNCIONÁRIOS E CONTAS DE ACESSO");
        try {
            List<UserDAO.EmployeeUserRow> rows = userService.listEmployeesWithUsers();
            if (rows.isEmpty()) {
                System.out.println("Nenhum funcionário cadastrado.");
                return;
            }

            System.out.printf("%-4s | %-24s | %-13s | %-6s | %-5s | %-12s | %-11s | %-6s%n",
                    "FUNC", "NOME", "CARGO", "ATIVO", "USER", "LOGIN", "PERFIL", "CONTA");
            ConsoleUtil.printDivider();

            for (UserDAO.EmployeeUserRow r : rows) {
                String userIdStr = r.idUser() != null ? String.valueOf(r.idUser()) : "-";
                String usernameStr = r.username() != null ? r.username() : "(sem conta)";
                String roleStr = r.roleName() != null ? r.roleName() : "-";
                String userStatus = r.userActive() != null ? (r.userActive() ? "ATIVA" : "INAT.") : "-";

                System.out.printf("%-4d | %-24s | %-13s | %-6s | %-5s | %-12s | %-11s | %-6s%n",
                        r.idEmployee(),
                        truncate(r.employeeName(), 24),
                        r.position(),
                        r.employeeActive() ? "SIM" : "NÃO",
                        userIdStr,
                        truncate(usernameStr, 12),
                        roleStr,
                        userStatus);
            }
        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
        }
    }

    private static void createEmployeeFlow() {
        ConsoleUtil.printHeader("CADASTRAR FUNCIONÁRIO");
        String name = ConsoleUtil.readRequiredString("Nome completo: ");
        String cpf = ConsoleUtil.readRequiredString("CPF (11 dígitos): ");
        String email = ConsoleUtil.readString("E-mail (opcional - ENTER para pular): ");

        System.out.println("\nCargo na empresa:");
        System.out.println("[1] ADMINISTRATOR");
        System.out.println("[2] MANAGER");
        System.out.println("[3] SALESPERSON");
        System.out.println("[4] STOCK_CLERK");
        int posOption = ConsoleUtil.readInt("Escolha o cargo: ");
        String position = switch (posOption) {
            case 1 -> "ADMINISTRATOR";
            case 2 -> "MANAGER";
            case 3 -> "SALESPERSON";
            case 4 -> "STOCK_CLERK";
            default -> null;
        };
        if (position == null) {
            System.out.println("Cargo inválido.");
            ConsoleUtil.pause();
            return;
        }

        String dateInput = ConsoleUtil.readString("Data de admissão (AAAA-MM-DD ou ENTER para hoje): ");
        LocalDate hireDate;
        if (dateInput.isBlank()) {
            hireDate = LocalDate.now();
        } else {
            try {
                hireDate = LocalDate.parse(dateInput);
            } catch (DateTimeParseException e) {
                System.out.println("Data inválida. Use o formato AAAA-MM-DD (ex.: 2026-11-29).");
                ConsoleUtil.pause();
                return;
            }
        }

        try {
            int id = userService.createEmployee(name, cpf, email, position, hireDate);
            System.out.println("\nFuncionário cadastrado com sucesso! ID: " + id);
        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
        }
        ConsoleUtil.pause();
    }

    private static void createUserFlow() {
        ConsoleUtil.printHeader("CRIAR CONTA DE USUÁRIO");
        listEmployeesAndUsers();
        ConsoleUtil.printDivider();

        int employeeId = ConsoleUtil.readInt("ID do funcionário (sem conta): ");
        String username = ConsoleUtil.readRequiredString("Login (username): ");
        String password = ConsoleUtil.readPassword("Senha inicial (mínimo 6 caracteres): ");

        String roleName = selectRole();
        if (roleName == null) return;

        try {
            int userId = userService.createUser(employeeId, username, password, roleName);
            System.out.println("\nConta criada com sucesso! ID do usuário: " + userId + " | Perfil: " + roleName);
            System.out.println("Senha armazenada com segurança usando hash BCrypt.");
        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
        }
        ConsoleUtil.pause();
    }

    private static void changeUserRoleFlow() {
        listEmployeesAndUsers();
        int userId = ConsoleUtil.readInt("\nID do usuário (coluna USER): ");
        String newRole = selectRole();
        if (newRole == null) return;

        try {
            userService.changeUserRole(userId, newRole);
            System.out.println("\nPerfil alterado para " + newRole + " com sucesso!");
        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
        }
        ConsoleUtil.pause();
    }

    private static void resetPasswordFlow() {
        listEmployeesAndUsers();
        int userId = ConsoleUtil.readInt("\nID do usuário (coluna USER): ");
        String newPassword = ConsoleUtil.readPassword("Nova senha (mínimo 6 caracteres): ");

        try {
            userService.resetUserPassword(userId, newPassword);
            System.out.println("\nSenha redefinida com sucesso!");
        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
        }
        ConsoleUtil.pause();
    }

    private static void toggleUserActiveFlow() {
        listEmployeesAndUsers();
        int userId = ConsoleUtil.readInt("\nID do usuário (coluna USER) para ativar/desativar: ");

        try {
            userService.toggleUserActive(userId);
            System.out.println("\nStatus da conta de usuário alterado com sucesso!");
        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
        }
        ConsoleUtil.pause();
    }

    private static void toggleEmployeeActiveFlow() {
        listEmployeesAndUsers();
        int employeeId = ConsoleUtil.readInt("\nID do funcionário (coluna FUNC) para ativar/desativar: ");

        try {
            userService.toggleEmployeeActive(employeeId);
            System.out.println("\nStatus do funcionário alterado com sucesso!");
        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
        }
        ConsoleUtil.pause();
    }

    private static String selectRole() {
        System.out.println("\nPerfil de acesso (Role):");
        System.out.println("[1] ADMIN");
        System.out.println("[2] MANAGER");
        System.out.println("[3] SALESPERSON");
        System.out.println("[4] STOCK_CLERK");
        System.out.println("[5] VIEWER");
        int opt = ConsoleUtil.readInt("Escolha o perfil: ");

        return switch (opt) {
            case 1 -> "ADMIN";
            case 2 -> "MANAGER";
            case 3 -> "SALESPERSON";
            case 4 -> "STOCK_CLERK";
            case 5 -> "VIEWER";
            default -> {
                System.out.println("Perfil inválido.");
                ConsoleUtil.pause();
                yield null;
            }
        };
    }

    private static String truncate(String text, int max) {
        if (text == null) return "-";
        return text.length() <= max ? text : text.substring(0, max - 3) + "...";
    }
}