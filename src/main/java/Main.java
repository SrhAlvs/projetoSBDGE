import config.SessionContext;
import exception.BusinessException;
import exception.CancelOperationException;
import service.AuthService;
import ui.CustomerMenu;
import ui.InventoryMenu;
import ui.ProductMenu;
import ui.ReportMenu;
import ui.SaleMenu;
import ui.SupplierMenu;
import ui.UserMenu;
import util.ConsoleUtil;

public class Main {

    private static final AuthService authService = new AuthService();

    public static void main(String[] args) {
        boolean running = true;

        while (running) {
            ConsoleUtil.printHeader("SBDGE - LOGIN");
            System.out.println("Digite 'sair' a qualquer momento para voltar ou encerrar.\n");

            String username;
            try {
                username = ConsoleUtil.readString("Usuário: ");
            } catch (CancelOperationException e) {
                running = false;
                continue;
            }

            String password;
            try {
                password = ConsoleUtil.readPassword("Senha: ");
            } catch (CancelOperationException e) {
                System.out.println("\nLogin cancelado.");
                continue;
            }

            System.out.println("\nAutenticando...");

            try {
                String dbSessionInfo = authService.login(username, password);
                System.out.println("Login realizado com sucesso!");
                System.out.println("Bem-vindo(a), " + SessionContext.getEmployeeName()
                        + " [" + SessionContext.getRoleName() + "]");
                System.out.println("Conexão ativa: " + dbSessionInfo);

                runRoleMenuLoop();

            } catch (BusinessException e) {
                System.out.println("\n[ERRO DE AUTENTICAÇÃO] " + e.getMessage());
                ConsoleUtil.pause();
            }
        }

        System.out.println("\nSistema encerrado.");
    }

    private static void runRoleMenuLoop() {
        boolean loggedIn = true;

        while (loggedIn && SessionContext.isAuthenticated()) {
            String role = SessionContext.getRoleName();
            ConsoleUtil.printHeader("SBDGE - MENU PRINCIPAL (" + role + ")");
            System.out.println("Usuário: " + SessionContext.getUsername() + " | " + SessionContext.getEmployeeName());
            ConsoleUtil.printDivider();

            switch (role) {
                case "ADMIN" -> {
                    System.out.println("[1] Usuários e Funcionários");
                    System.out.println("[2] Produtos e Categorias");
                    System.out.println("[3] Clientes");
                    System.out.println("[4] Fornecedores");
                    System.out.println("[5] Estoque");
                    System.out.println("[6] Vendas");
                    System.out.println("[7] Auditoria");
                    System.out.println("[8] Relatórios");
                    System.out.println("[9] Logs");
                }
                case "MANAGER" -> {
                    System.out.println("[1] Produtos e Categorias");
                    System.out.println("[2] Clientes");
                    System.out.println("[3] Fornecedores");
                    System.out.println("[4] Estoque");
                    System.out.println("[5] Vendas e Cancelamentos");
                    System.out.println("[6] Auditoria");
                    System.out.println("[7] Relatórios");
                    System.out.println("[8] Logs");
                }
                case "SALESPERSON" -> {
                    System.out.println("[1] Clientes");
                    System.out.println("[2] Consultar Produtos");
                    System.out.println("[3] Realizar Venda");
                    System.out.println("[4] Consultar Vendas");
                }
                case "STOCK_CLERK" -> {
                    System.out.println("[1] Consultar Estoque");
                    System.out.println("[2] Entrada de Mercadoria");
                    System.out.println("[3] Saída / Ajuste de Mercadoria");
                    System.out.println("[4] Histórico de Movimentações");
                    System.out.println("[5] Alerta de Estoque Baixo");
                }
                case "VIEWER" -> {
                    System.out.println("[1] Consultar Produtos");
                    System.out.println("[2] Consultar Estoque");
                    System.out.println("[3] Relatórios");
                }
                default -> System.out.println("Perfil sem menu configurado.");
            }

            System.out.println("[0] Logout (Trocar usuário)");
            int option = ConsoleUtil.readMenuOption("\nEscolha uma opção: ");

            if (option == 0) {
                authService.logout();
                System.out.println("Logout realizado com sucesso.");
                loggedIn = false;
                continue;
            }

            ConsoleUtil.runCancellable(() -> dispatchOption(role, option));
        }
    }

    private static void dispatchOption(String role, int option) {
        switch (role) {
            case "ADMIN" -> {
                switch (option) {
                    case 1 -> UserMenu.showMenu();
                    case 2 -> ProductMenu.showMenu();
                    case 3 -> CustomerMenu.showMenu();
                    case 4 -> SupplierMenu.showMenu();
                    case 5 -> InventoryMenu.showMenu();
                    case 6 -> SaleMenu.showMenu();
                    case 7 -> ReportMenu.showAuditHistory();
                    case 8 -> ReportMenu.showReportsMenu();
                    case 9 -> ReportMenu.showLogsMenu();
                    default -> invalidOption();
                }
            }
            case "MANAGER" -> {
                switch (option) {
                    case 1 -> ProductMenu.showMenu();
                    case 2 -> CustomerMenu.showMenu();
                    case 3 -> SupplierMenu.showMenu();
                    case 4 -> InventoryMenu.showMenu();
                    case 5 -> SaleMenu.showMenu();
                    case 6 -> ReportMenu.showAuditHistory();
                    case 7 -> ReportMenu.showReportsMenu();
                    case 8 -> ReportMenu.showLogsMenu();
                    default -> invalidOption();
                }
            }
            case "SALESPERSON" -> {
                switch (option) {
                    case 1 -> CustomerMenu.showMenu();
                    case 2 -> { ReportMenu.showProductCatalog(false); ConsoleUtil.pause(); }
                    case 3 -> SaleMenu.showSalespersonSaleFlow();
                    case 4 -> SaleMenu.consultSalesFlow();
                    default -> invalidOption();
                }
            }
            case "STOCK_CLERK" -> {
                switch (option) {
                    case 1 -> { ReportMenu.showProductCatalog(true); ConsoleUtil.pause(); }
                    case 2 -> InventoryMenu.registerEntryFlow();
                    case 3 -> InventoryMenu.registerExitOrAdjustmentFlow();
                    case 4 -> { ReportMenu.showInventoryHistory(); ConsoleUtil.pause(); }
                    case 5 -> { ReportMenu.showLowInventoryAlert(); ConsoleUtil.pause(); }
                    default -> invalidOption();
                }
            }
            case "VIEWER" -> {
                switch (option) {
                    case 1 -> { ReportMenu.showProductCatalog(false); ConsoleUtil.pause(); }
                    case 2 -> { ReportMenu.showProductCatalog(true); ConsoleUtil.pause(); }
                    case 3 -> ReportMenu.showReportsMenu();
                    default -> invalidOption();
                }
            }
            default -> invalidOption();
        }
    }

    private static void invalidOption() {
        System.out.println("\nOpção inválida.");
        ConsoleUtil.pause();
    }
}