package ui;

import config.SessionContext;
import dao.SaleDAO;
import exception.BusinessException;
import exception.CancelOperationException;
import service.SaleService;
import util.ConsoleUtil;

import java.math.BigDecimal;
import java.util.List;

/*
* Monta o carrinho interativo de venda
* (mostrando em tempo real o total recalculado pelas triggers e o saldo restante),
* suporta 1 pagamento ou múltiplos pagamentos parciais (ex.: PIX + Cartão)
* e inclui o cancelamento com estorno de estoque/pagamento para ADMIN e MANAGER.
* */
public class SaleMenu {

    private static final SaleService saleService = new SaleService();

    // Menu completo de vendas (ADMIN e MANAGER)
    public static void showMenu() {
        boolean back = false;
        while (!back) {
            ConsoleUtil.printHeader("GESTÃO DE VENDAS");
            System.out.println("[1] Nova Venda");
            System.out.println("[2] Continuar / Finalizar Venda Pendente");
            System.out.println("[3] Consultar Vendas");
            System.out.println("[4] Cancelar Venda (com estorno se concluída)");
            System.out.println("[0] Voltar");

            int option = ConsoleUtil.readMenuOption("\nEscolha uma opção: ");
            if (option == 0) {
                back = true;
                continue;
            }

            ConsoleUtil.runCancellable(() -> {
                switch (option) {
                    case 1 -> newSaleFlow();
                    case 2 -> resumePendingSaleFlow();
                    case 3 -> consultSalesFlow();
                    case 4 -> cancelSaleFlow();
                    default -> System.out.println("Opção inválida.");
                }
            });
        }
    }

    public static void showSalespersonSaleFlow() {
        ConsoleUtil.printHeader("REALIZAR VENDA");
        System.out.println("[1] Iniciar Nova Venda");
        System.out.println("[2] Continuar / Finalizar Venda Pendente");
        System.out.println("[0] Voltar");

        int option = ConsoleUtil.readMenuOption("\nEscolha uma opção: ");
        if (option == 0) return;

        ConsoleUtil.runCancellable(() -> {
            switch (option) {
                case 1 -> newSaleFlow();
                case 2 -> resumePendingSaleFlow();
                default -> {
                    System.out.println("Opção inválida.");
                    ConsoleUtil.pause();
                }
            }
        });
    }

    public static void consultSalesFlow() {
        boolean back = false;
        while (!back) {
            ConsoleUtil.printHeader("CONSULTAR VENDAS");
            System.out.println("[1] Listar Todas as Vendas");
            System.out.println("[2] Listar Vendas Pendentes (PENDING)");
            System.out.println("[3] Listar Vendas Concluídas (COMPLETED)");
            System.out.println("[4] Listar Vendas Canceladas (CANCELED)");
            System.out.println("[5] Detalhar Itens de uma Venda");
            System.out.println("[0] Voltar");

            int option = ConsoleUtil.readMenuOption("\nEscolha uma opção: ");
            if (option == 0) {
                back = true;
                continue;
            }

            ConsoleUtil.runCancellable(() -> {
                switch (option) {
                    case 1 -> { ReportMenu.showSalesSummary(null); ConsoleUtil.pause(); }
                    case 2 -> { ReportMenu.showSalesSummary("PENDING"); ConsoleUtil.pause(); }
                    case 3 -> { ReportMenu.showSalesSummary("COMPLETED"); ConsoleUtil.pause(); }
                    case 4 -> { ReportMenu.showSalesSummary("CANCELED"); ConsoleUtil.pause(); }
                    case 5 -> { ReportMenu.showSaleDetailsPrompt(); ConsoleUtil.pause(); }
                    default -> System.out.println("Opção inválida.");
                }
            });
        }
    }

    private static void manageCartLoop(int saleId) {
        boolean exitCart = false;

        while (!exitCart) {
            try {
                SaleDAO.SaleFinancialStatus status = saleService.getSaleStatus(saleId);
                if (!"PENDING".equals(status.status())) {
                    System.out.println("\nVenda #" + saleId + " encerrada com status: " + status.status());
                    ConsoleUtil.pause();
                    return;
                }

                ConsoleUtil.printHeader("CARRINHO DA VENDA #" + saleId + " (" + status.status() + ")");
                System.out.printf("Itens: %d | Total: R$ %.2f | Pago: R$ %.2f | Restante: R$ %.2f%n",
                        status.itemCount(),
                        status.totalAmount(),
                        status.totalPaid(),
                        status.remainingBalance());
                ConsoleUtil.printDivider();

                System.out.println("[1] Adicionar Produto / Serviço");
                System.out.println("[2] Remover Item do Carrinho");
                System.out.println("[3] Ver Itens da Venda");
                System.out.println("[4] Registrar Pagamento Parcial (ex.: PIX + Cartão)");
                System.out.println("[5] Finalizar Venda (Baixar estoque e concluir)");
                System.out.println("[0] Sair e deixar venda PENDENTE");

                int option = ConsoleUtil.readMenuOption("\nEscolha uma opção: ");
                if (option == 0) {
                    exitCart = true;
                    continue;
                }

                try {
                    switch (option) {
                        case 1 -> addItemPrompt(saleId);
                        case 2 -> removeItemPrompt(saleId);
                        case 3 -> { ReportMenu.showSaleDetails(saleId); ConsoleUtil.pause(); }
                        case 4 -> registerPartialPaymentPrompt(saleId);
                        case 5 -> {
                            if (finalizeSalePrompt(saleId, status)) {
                                exitCart = true;
                            }
                        }
                        default -> System.out.println("Opção inválida.");
                    }
                } catch (CancelOperationException e) {
                    System.out.println("\nOperação cancelada. Voltando ao carrinho da venda #" + saleId + "...");
                }
            } catch (BusinessException e) {
                System.out.println("\n[ERRO] " + e.getMessage());
                ConsoleUtil.pause();
            }
        }
    }

    public static void newSaleFlow() {
        ConsoleUtil.printHeader("NOVA VENDA");
        try {
            List<SaleDAO.CustomerBasic> customers = saleService.listCustomersBasic();
            if (!customers.isEmpty()) {
                System.out.println("Clientes cadastrados:");
                for (SaleDAO.CustomerBasic c : customers) {
                    System.out.printf("  [%d] %s (%s)%n", c.idCustomer(), c.name(), c.cpfCnpj());
                }
                ConsoleUtil.printDivider();
            }

            Integer customerId = ConsoleUtil.readOptionalInt("ID do cliente (ou ENTER para consumidor não identificado): ");
            int saleId = saleService.createSale(customerId);
            System.out.println("\nVenda #" + saleId + " iniciada com sucesso!");

            manageCartLoop(saleId);

        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
            ConsoleUtil.pause();
        }
    }

    public static void resumePendingSaleFlow() {
        ReportMenu.showSalesSummary("PENDING");
        int saleId = ConsoleUtil.readInt("\nInforme o ID da venda PENDING (ou 0 para voltar): ");
        if (saleId == 0) {
            return;
        }

        try {
            SaleDAO.SaleFinancialStatus status = saleService.getSaleStatus(saleId);
            if (!"PENDING".equals(status.status())) {
                System.out.println("\n[ERRO] A venda #" + saleId + " não está PENDING (status atual: " + status.status() + ").");
                ConsoleUtil.pause();
                return;
            }
            manageCartLoop(saleId);
        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
            ConsoleUtil.pause();
        }
    }

    private static void addItemPrompt(int saleId) {
        ReportMenu.showProductCatalog(false);
        ConsoleUtil.printDivider();

        int productId = ConsoleUtil.readInt("ID do produto ou serviço: ");
        BigDecimal quantity = ConsoleUtil.readBigDecimal("Quantidade: ");

        try {
            saleService.addItem(saleId, productId, quantity);
            System.out.println("\nItem adicionado! Preço unitário e total recalculados automaticamente pelo banco.");
        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
        }
        ConsoleUtil.pause();
    }

    private static void removeItemPrompt(int saleId) {
        ReportMenu.showSaleDetails(saleId);
        int saleItemId = ConsoleUtil.readInt("\nInforme o ID do item (ou 0 para cancelar): ");
        if (saleItemId == 0) return;

        try {
            saleService.removeItem(saleId, saleItemId);
            System.out.println("\nItem removido e total da venda atualizado.");
        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
        }
        ConsoleUtil.pause();
    }

    private static void registerPartialPaymentPrompt(int saleId) {
        String method = selectPaymentMethod();
        if (method == null) return;

        BigDecimal amount = ConsoleUtil.readBigDecimal("Valor deste pagamento (R$): ");
        try {
            saleService.registerPartialPayment(saleId, method, amount);
            System.out.println("\nPagamento parcial registrado com sucesso!");
        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
        }
        ConsoleUtil.pause();
    }

    private static boolean finalizeSalePrompt(int saleId, SaleDAO.SaleFinancialStatus status) {
        ConsoleUtil.printHeader("FINALIZAR VENDA #" + saleId);
        System.out.printf("Total da venda: R$ %.2f%n", status.totalAmount());
        System.out.printf("Já pago:        R$ %.2f%n", status.totalPaid());
        System.out.printf("Saldo restante: R$ %.2f%n", status.remainingBalance());
        ConsoleUtil.printDivider();

        String method = null;
        BigDecimal amount = null;

        if (status.remainingBalance().compareTo(BigDecimal.ZERO) > 0) {
            method = selectPaymentMethod();
            if (method == null) return false;
            amount = ConsoleUtil.readBigDecimal("Valor do pagamento final (R$): ");
        } else {
            System.out.println("O valor total já foi coberto pelos pagamentos registrados. Concluindo venda...");
        }

        try {
            saleService.finalizeSale(saleId, method, amount);

            BigDecimal paidNow = amount != null ? amount : BigDecimal.ZERO;
            BigDecimal change = status.totalPaid().add(paidNow).subtract(status.totalAmount());

            System.out.println("\nVenda #" + saleId + " FINALIZADA com sucesso!");
            System.out.println("Estoque dos produtos físicos atualizado e auditoria registrada.");
            if (change.compareTo(BigDecimal.ZERO) > 0) {
                System.out.printf("Troco a devolver ao cliente: R$ %.2f%n", change);
            }
            ConsoleUtil.pause();
            return true;

        } catch (BusinessException e) {
            System.out.println("\n[TRANSAÇÃO REVERTIDA / ROLLBACK] " + e.getMessage());
            ConsoleUtil.pause();
            return false;
        }
    }

    public static void cancelSaleFlow() {
        if (!"ADMIN".equals(SessionContext.getRoleName()) && !"MANAGER".equals(SessionContext.getRoleName())) {
            System.out.println("\n[ACESSO NEGADO] Apenas ADMIN e MANAGER podem cancelar vendas.");
            ConsoleUtil.pause();
            return;
        }

        ReportMenu.showSalesSummary(null);
        int saleId = ConsoleUtil.readInt("\nInforme o ID da venda a cancelar (ou 0 para voltar): ");
        if (saleId == 0) return;

        String reason = ConsoleUtil.readRequiredString("Motivo do cancelamento: ");

        try {
            saleService.cancelSale(saleId, reason);
            System.out.println("\nVenda #" + saleId + " cancelada com sucesso! (Produtos físicos e pagamentos estornados se já concluída.)");
        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
        }
        ConsoleUtil.pause();
    }

    private static String selectPaymentMethod() {
        System.out.println("\nForma de pagamento:");
        System.out.println("[1] Dinheiro (CASH)");
        System.out.println("[2] PIX");
        System.out.println("[3] Cartão de Crédito (CREDIT_CARD)");
        System.out.println("[4] Cartão de Débito (DEBIT_CARD)");
        System.out.println("[5] Transferência Bancária (BANK_TRANSFER)");
        System.out.println("[0] Cancelar");

        int option = ConsoleUtil.readInt("Escolha: ");
        return switch (option) {
            case 1 -> "CASH";
            case 2 -> "PIX";
            case 3 -> "CREDIT_CARD";
            case 4 -> "DEBIT_CARD";
            case 5 -> "BANK_TRANSFER";
            default -> null;
        };
    }
}