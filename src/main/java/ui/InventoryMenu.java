package ui;

import exception.BusinessException;
import service.InventoryService;
import util.ConsoleUtil;

import java.math.BigDecimal;

/*
* Menu completo de estoque para ADMIN/MANAGER
* e métodos diretos (registerEntryFlow e registerExitOrAdjustmentFlow)
* para o menu enxuto do STOCK_CLERK.
* */
public class InventoryMenu {

    private static final InventoryService inventoryService = new InventoryService();

    public static void showMenu() {
        boolean back = false;
        while (!back) {
            ConsoleUtil.printHeader("GESTÃO DE ESTOQUE");
            System.out.println("[1] Consultar Estoque Atual");
            System.out.println("[2] Alerta de Estoque Baixo / Zerado");
            System.out.println("[3] Entrada de Mercadoria (ENTRY)");
            System.out.println("[4] Saída ou Ajuste de Estoque");
            System.out.println("[5] Definir Estoque Mínimo");
            System.out.println("[6] Histórico de Movimentações");
            System.out.println("[0] Voltar");

            int option = ConsoleUtil.readMenuOption("\nEscolha uma opção: ");
            if (option == 0) {
                back = true;
                continue;
            }

            ConsoleUtil.runCancellable(() -> {
                switch (option) {
                    case 1 -> { ReportMenu.showProductCatalog(true); ConsoleUtil.pause(); }
                    case 2 -> { ReportMenu.showLowInventoryAlert(); ConsoleUtil.pause(); }
                    case 3 -> registerEntryFlow();
                    case 4 -> registerExitOrAdjustmentFlow();
                    case 5 -> updateMinimumInventoryFlow();
                    case 6 -> { ReportMenu.showInventoryHistory(); ConsoleUtil.pause(); }
                    default -> System.out.println("Opção inválida.");
                }
            });
        }
    }

    public static void registerEntryFlow() {
        ConsoleUtil.printHeader("ENTRADA DE MERCADORIA");
        ReportMenu.showProductCatalog(true);
        ConsoleUtil.printDivider();

        int productId = ConsoleUtil.readInt("ID do produto: ");
        BigDecimal quantity = ConsoleUtil.readBigDecimal("Quantidade de entrada: ");
        String reason = ConsoleUtil.readRequiredString("Motivo / Nota Fiscal: ");

        try {
            inventoryService.registerMovement(productId, "ENTRY", quantity, reason);
            System.out.println("\nEntrada de estoque registrada com sucesso!");
        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
        }
        ConsoleUtil.pause();
    }

    public static void registerExitOrAdjustmentFlow() {
        ConsoleUtil.printHeader("SAÍDA OU AJUSTE DE ESTOQUE");
        ReportMenu.showProductCatalog(true);
        ConsoleUtil.printDivider();

        System.out.println("Tipo de movimentação:");
        System.out.println("[1] Saída avulsa (EXIT)");
        System.out.println("[2] Ajuste positivo (ADJUSTMENT_IN)");
        System.out.println("[3] Ajuste negativo / perda / avaria (ADJUSTMENT_OUT)");
        int typeOption = ConsoleUtil.readInt("Escolha o tipo: ");

        String movementType = switch (typeOption) {
            case 1 -> "EXIT";
            case 2 -> "ADJUSTMENT_IN";
            case 3 -> "ADJUSTMENT_OUT";
            default -> null;
        };

        if (movementType == null) {
            System.out.println("Tipo de movimentação inválido.");
            ConsoleUtil.pause();
            return;
        }

        int productId = ConsoleUtil.readInt("ID do produto: ");
        BigDecimal quantity = ConsoleUtil.readBigDecimal("Quantidade: ");
        String reason = ConsoleUtil.readRequiredString("Motivo da movimentação: ");

        try {
            inventoryService.registerMovement(productId, movementType, quantity, reason);
            System.out.println("\nMovimentação (" + movementType + ") registrada com sucesso!");
        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
        }
        ConsoleUtil.pause();
    }

    private static void updateMinimumInventoryFlow() {
        ConsoleUtil.printHeader("DEFINIR ESTOQUE MÍNIMO");
        ReportMenu.showProductCatalog(true);
        ConsoleUtil.printDivider();

        int productId = ConsoleUtil.readInt("ID do produto: ");
        BigDecimal minQty = ConsoleUtil.readBigDecimal("Novo estoque mínimo: ");

        try {
            inventoryService.updateMinimumInventory(productId, minQty);
            System.out.println("\nEstoque mínimo atualizado com sucesso!");
        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
        }
        ConsoleUtil.pause();
    }
}