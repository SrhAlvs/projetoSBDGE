package ui;

import dao.ReportDAO;
import exception.BusinessException;
import service.AuthService;
import util.ConsoleUtil;
import util.SqlExceptionTranslator;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.format.DateTimeFormatter;
import java.util.List;

/*
* Formata os relatórios no console,
* exibe a trilha de auditoria no formato dos slides
* (ID, usuário, operação, tabela, registro, valor antigo, valor novo e data)
* e permite ler tanto os logs do banco quanto o arquivo logs/sbdge.log.
* */
public class ReportMenu {

    private static final ReportDAO reportDAO = new ReportDAO();
    private static final DateTimeFormatter BR_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    public static void showReportsMenu() {
        boolean back = false;
        while (!back) {
            ConsoleUtil.printHeader("RELATÓRIOS DO SISTEMA");
            System.out.println("[1] Catálogo Geral de Produtos e Serviços");
            System.out.println("[2] Alerta de Estoque Baixo / Zerado");
            System.out.println("[3] Resumo Geral de Vendas");
            System.out.println("[4] Consultar Itens Detalhados de uma Venda");
            System.out.println("[0] Voltar");

            int option = ConsoleUtil.readMenuOption("\nEscolha uma opção: ");
            if (option == 0) {
                back = true;
                continue;
            }

            ConsoleUtil.runCancellable(() -> {
                switch (option) {
                    case 1 -> { showProductCatalog(false); ConsoleUtil.pause(); }
                    case 2 -> { showLowInventoryAlert(); ConsoleUtil.pause(); }
                    case 3 -> { showSalesSummary(null); ConsoleUtil.pause(); }
                    case 4 -> { showSaleDetailsPrompt(); ConsoleUtil.pause(); }
                    default -> System.out.println("Opção inválida.");
                }
            });
        }
    }

    public static void showLogsMenu() {
        try {
            AuthService.requireRoles("VIEW_LOGS", "ADMIN", "MANAGER");
        } catch (BusinessException e) {
            System.out.println("\n[ACESSO NEGADO] " + e.getMessage());
            ConsoleUtil.pause();
            return;
        }

        boolean back = false;
        while (!back) {
            ConsoleUtil.printHeader("LOGS DO SISTEMA");
            System.out.println("[1] Logs de Operações (Banco: operation_log)");
            System.out.println("[2] Logs de Acesso (Banco: access_log)");
            System.out.println("[3] Visualizar Arquivo de Log (logs/sbdge.log)");
            System.out.println("[0] Voltar");

            int option = ConsoleUtil.readMenuOption("\nEscolha uma opção: ");
            if (option == 0) {
                back = true;
                continue;
            }

            ConsoleUtil.runCancellable(() -> {
                switch (option) {
                    case 1 -> { showOperationLogs(); ConsoleUtil.pause(); }
                    case 2 -> { showAccessLogs(); ConsoleUtil.pause(); }
                    case 3 -> { showLogFile(); ConsoleUtil.pause(); }
                    default -> System.out.println("Opção inválida.");
                }
            });
        }
    }

    public static void showProductCatalog(boolean onlyPhysicalProducts) {
        ConsoleUtil.printHeader(onlyPhysicalProducts ? "ESTOQUE DE PRODUTOS FÍSICOS" : "CATÁLOGO DE PRODUTOS E SERVIÇOS");
        try {
            List<ReportDAO.CatalogRow> rows = reportDAO.listProductCatalog(onlyPhysicalProducts);
            if (rows.isEmpty()) {
                System.out.println("Nenhum item encontrado.");
                return;
            }

            System.out.printf("%-4s | %-10s | %-34s | %-7s | %-10s | %-9s | %-14s%n",
                    "ID", "SKU", "NOME", "TIPO", "PREÇO", "ESTOQUE", "STATUS");
            ConsoleUtil.printDivider();

            for (ReportDAO.CatalogRow r : rows) {
                String stock = r.stockQuantity() != null ? String.format("%.3f", r.stockQuantity()) : "N/A";
                System.out.printf("%-4d | %-10s | %-34s | %-7s | R$ %7.2f | %-9s | %-14s%n",
                        r.idProduct(),
                        r.sku(),
                        truncate(r.productName(), 34),
                        r.type(),
                        r.price(),
                        stock,
                        r.stockStatus());
            }
        } catch (SQLException e) {
            System.out.println("\n[ERRO] " + SqlExceptionTranslator.translate(e).getMessage());
        }
    }

    public static void showLowInventoryAlert() {
        ConsoleUtil.printHeader("ALERTA DE ESTOQUE BAIXO OU ZERADO");
        try {
            List<ReportDAO.LowStockRow> rows = reportDAO.listLowInventoryAlerts();
            if (rows.isEmpty()) {
                System.out.println("Nenhum produto abaixo do estoque mínimo no momento.");
                return;
            }

            System.out.printf("%-4s | %-10s | %-32s | %-8s | %-8s | %-8s%n",
                    "ID", "SKU", "PRODUTO", "ATUAL", "MÍNIMO", "FALTAM");
            ConsoleUtil.printDivider();

            for (ReportDAO.LowStockRow r : rows) {
                System.out.printf("%-4d | %-10s | %-32s | %8.3f | %8.3f | %8.3f%n",
                        r.idProduct(),
                        r.sku(),
                        truncate(r.productName(), 32),
                        r.currentQuantity(),
                        r.minimumInventory(),
                        r.missingQuantity());
            }
        } catch (SQLException e) {
            System.out.println("\n[ERRO] " + SqlExceptionTranslator.translate(e).getMessage());
        }
    }

    public static void showInventoryHistory() {
        ConsoleUtil.printHeader("HISTÓRICO DE MOVIMENTAÇÕES DE ESTOQUE (ÚLTIMAS 30)");
        try {
            List<ReportDAO.MovementRow> rows = reportDAO.listInventoryMovements(30);
            if (rows.isEmpty()) {
                System.out.println("Nenhuma movimentação registrada.");
                return;
            }

            for (ReportDAO.MovementRow r : rows) {
                String saleInfo = r.saleId() != null ? " | Venda #" + r.saleId() : "";
                System.out.printf("#%-4d [%s] %-14s | %-10s %-28s | Qtd: %.3f | Usuário: %s%s%n",
                        r.idMovement(),
                        formatTimestamp(r.createdAt()),
                        r.movementType(),
                        r.sku(),
                        truncate(r.productName(), 28),
                        r.quantity(),
                        r.performedBy(),
                        saleInfo);
                if (r.reason() != null && !r.reason().isBlank()) {
                    System.out.println("      Motivo: " + r.reason());
                }
            }
        } catch (SQLException e) {
            System.out.println("\n[ERRO] " + SqlExceptionTranslator.translate(e).getMessage());
        }
    }

    public static void showSalesSummary(String statusFilter) {
        String title = statusFilter == null ? "RESUMO DE VENDAS" : "VENDAS COM STATUS: " + statusFilter;
        ConsoleUtil.printHeader(title);
        try {
            List<ReportDAO.SaleSummaryRow> rows = reportDAO.listSalesSummary(statusFilter);
            if (rows.isEmpty()) {
                System.out.println("Nenhuma venda encontrada.");
                return;
            }

            System.out.printf("%-5s | %-19s | %-9s | %-22s | %-10s | %-10s | %-10s%n",
                    "VENDA", "DATA", "STATUS", "CLIENTE", "TOTAL", "PAGO", "SALDO");
            ConsoleUtil.printDivider();

            for (ReportDAO.SaleSummaryRow r : rows) {
                String customer = "UNIDENTIFIED_CUSTOMER".equals(r.customerName())
                        ? "Consumidor não ident."
                        : r.customerName();
                System.out.printf("#%-4d | %-19s | %-9s | %-22s | R$ %7.2f | R$ %7.2f | R$ %7.2f%n",
                        r.idSale(),
                        formatTimestamp(r.saleDate()),
                        r.status(),
                        truncate(customer, 22),
                        r.totalAmount(),
                        r.totalPaid(),
                        r.remainingBalance());
            }
        } catch (SQLException e) {
            System.out.println("\n[ERRO] " + SqlExceptionTranslator.translate(e).getMessage());
        }
    }

    public static void showSaleDetailsPrompt() {
        int saleId = ConsoleUtil.readInt("Informe o ID da venda para detalhar: ");
        showSaleDetails(saleId);
    }

    public static void showSaleDetails(int saleId) {
        ConsoleUtil.printHeader("ITENS DA VENDA #" + saleId);
        try {
            List<ReportDAO.SaleItemRow> rows = reportDAO.listSaleDetailedItems(saleId);
            if (rows.isEmpty()) {
                System.out.println("Nenhum item encontrado para a venda #" + saleId + ".");
                return;
            }

            System.out.printf("%-4s | %-10s | %-28s | %-7s | %-8s | %-10s | %-10s%n",
                    "ID", "SKU", "ITEM", "TIPO", "QTD", "UNITÁRIO", "SUBTOTAL");
            ConsoleUtil.printDivider();

            for (ReportDAO.SaleItemRow r : rows) {
                System.out.printf("%-4d | %-10s | %-28s | %-7s | %8.3f | R$ %7.2f | R$ %7.2f%n",
                        r.idSaleItem(),
                        r.sku(),
                        truncate(r.productName(), 28),
                        r.productType(),
                        r.quantity(),
                        r.unitPrice(),
                        r.subtotal());
            }
        } catch (SQLException e) {
            System.out.println("\n[ERRO] " + SqlExceptionTranslator.translate(e).getMessage());
        }
    }

    public static void showAuditHistory() {
        try {
            AuthService.requireRoles("VIEW_AUDIT", "ADMIN", "MANAGER");
        } catch (BusinessException e) {
            System.out.println("\n[ACESSO NEGADO] " + e.getMessage());
            ConsoleUtil.pause();
            return;
        }

        ConsoleUtil.printHeader("TRILHA DE AUDITORIA (ÚLTIMOS 20 REGISTROS)");
        try {
            List<ReportDAO.AuditRow> rows = reportDAO.listAuditHistory(20);
            if (rows.isEmpty()) {
                System.out.println("Nenhum registro de auditoria encontrado.");
                ConsoleUtil.pause();
                return;
            }

            for (ReportDAO.AuditRow r : rows) {
                System.out.println("ID: " + r.idAuditLog());
                System.out.println("Usuário: " + r.username() + " (" + r.employeeName() + ")");
                System.out.println("Operação: " + r.operation());
                System.out.println("Tabela: " + r.tableName());
                System.out.println("Registro: " + r.recordId());
                System.out.println("Antigo: " + (r.oldValue() != null ? r.oldValue() : "(vazio)"));
                System.out.println("Novo:   " + (r.newValue() != null ? r.newValue() : "(vazio)"));
                System.out.println("Data:   " + formatTimestamp(r.createdAt()));
                ConsoleUtil.printDivider();
            }
        } catch (SQLException e) {
            System.out.println("\n[ERRO] " + SqlExceptionTranslator.translate(e).getMessage());
        }
        ConsoleUtil.pause();
    }

    private static void showOperationLogs() {
        ConsoleUtil.printHeader("LOGS DE OPERAÇÕES (ÚLTIMOS 30)");
        try {
            List<ReportDAO.OperationLogRow> rows = reportDAO.listOperationLogs(30);
            if (rows.isEmpty()) {
                System.out.println("Nenhum log de operação encontrado.");
                return;
            }
            for (ReportDAO.OperationLogRow r : rows) {
                System.out.printf("#%-4d [%s] %-17s | %-20s | Usuário: %s%n",
                        r.idOperationLog(),
                        formatTimestamp(r.createdAt()),
                        r.result(),
                        r.operation(),
                        r.username());
                if (r.description() != null && !r.description().isBlank()) {
                    System.out.println("      " + r.description());
                }
            }
        } catch (SQLException e) {
            System.out.println("\n[ERRO] " + SqlExceptionTranslator.translate(e).getMessage());
        }
    }

    private static void showAccessLogs() {
        ConsoleUtil.printHeader("LOGS DE ACESSO (ÚLTIMOS 30)");
        try {
            List<ReportDAO.AccessLogRow> rows = reportDAO.listAccessLogs(30);
            if (rows.isEmpty()) {
                System.out.println("Nenhum log de acesso encontrado.");
                return;
            }
            for (ReportDAO.AccessLogRow r : rows) {
                System.out.printf("#%-4d [%s] %-14s | Usuário informado: %s%n",
                        r.idAccessLog(),
                        formatTimestamp(r.createdAt()),
                        r.event(),
                        r.providedUsername());
            }
        } catch (SQLException e) {
            System.out.println("\n[ERRO] " + SqlExceptionTranslator.translate(e).getMessage());
        }
    }

    private static void showLogFile() {
        ConsoleUtil.printHeader("ARQUIVO DE LOG (logs/sbdge.log)");
        Path path = Paths.get("logs", "sbdge.log");
        if (!Files.exists(path)) {
            System.out.println("Arquivo logs/sbdge.log ainda não existe.");
            return;
        }
        try {
            List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
            int start = Math.max(0, lines.size() - 60);
            for (int i = start; i < lines.size(); i++) {
                System.out.println(lines.get(i));
            }
        } catch (IOException e) {
            System.out.println("Erro ao ler arquivo de log: " + e.getMessage());
        }
    }

    private static String formatTimestamp(Timestamp ts) {
        return ts != null ? ts.toLocalDateTime().format(BR_DATE) : "-";
    }

    private static String truncate(String text, int max) {
        if (text == null) return "-";
        return text.length() <= max ? text : text.substring(0, max - 3) + "...";
    }
}