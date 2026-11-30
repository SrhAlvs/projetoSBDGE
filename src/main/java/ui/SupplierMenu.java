package ui;

import dao.SupplierDAO;
import exception.BusinessException;
import service.SupplierService;
import util.ConsoleUtil;

import java.util.List;

public class SupplierMenu {

    private static final SupplierService supplierService = new SupplierService();

    public static void showMenu() {
        boolean back = false;
        while (!back) {
            ConsoleUtil.printHeader("GESTÃO DE FORNECEDORES");
            System.out.println("[1] Listar Fornecedores");
            System.out.println("[2] Cadastrar Fornecedor");
            System.out.println("[3] Editar Fornecedor");
            System.out.println("[4] Ativar / Desativar Fornecedor");
            System.out.println("[5] Excluir Fornecedor");
            System.out.println("[0] Voltar");

            int option = ConsoleUtil.readMenuOption("\nEscolha uma opção: ");
            if (option == 0) {
                back = true;
                continue;
            }

            ConsoleUtil.runCancellable(() -> {
                switch (option) {
                    case 1 -> { listSuppliers(); ConsoleUtil.pause(); }
                    case 2 -> createSupplierFlow();
                    case 3 -> updateSupplierFlow();
                    case 4 -> toggleActiveFlow();
                    case 5 -> deleteSupplierFlow();
                    default -> System.out.println("Opção inválida.");
                }
            });
        }
    }

    public static void listSuppliers() {
        ConsoleUtil.printHeader("FORNECEDORES CADASTRADOS");
        try {
            List<SupplierDAO.SupplierRow> rows = supplierService.listAll();
            if (rows.isEmpty()) {
                System.out.println("Nenhum fornecedor cadastrado.");
                return;
            }

            System.out.printf("%-4s | %-28s | %-22s | %-15s | %-7s%n",
                    "ID", "RAZÃO SOCIAL", "NOME FANTASIA", "CNPJ", "STATUS");
            ConsoleUtil.printDivider();
            for (SupplierDAO.SupplierRow s : rows) {
                System.out.printf("%-4d | %-28s | %-22s | %-15s | %-7s%n",
                        s.idSupplier(),
                        truncate(s.companyName(), 28),
                        truncate(s.tradeName() != null ? s.tradeName() : "-", 22),
                        s.cnpj(),
                        s.active() ? "ATIVO" : "INATIVO");
            }
        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
        }
    }

    private static void createSupplierFlow() {
        ConsoleUtil.printHeader("CADASTRAR FORNECEDOR");
        String companyName = ConsoleUtil.readRequiredString("Razão Social: ");
        String tradeName = ConsoleUtil.readString("Nome Fantasia (opcional - ENTER para pular): ");
        String cnpj = ConsoleUtil.readRequiredString("CNPJ (14 dígitos): ");
        String email = ConsoleUtil.readString("E-mail (opcional - ENTER para pular): ");

        try {
            int id = supplierService.create(companyName, tradeName, cnpj, email);
            System.out.println("\nFornecedor cadastrado com sucesso! ID: " + id);
        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
        }
        ConsoleUtil.pause();
    }

    private static void updateSupplierFlow() {
        listSuppliers();
        int id = ConsoleUtil.readInt("\nID do fornecedor para editar: ");

        try {
            SupplierDAO.SupplierRow current = supplierService.findById(id);
            ConsoleUtil.printDivider();
            System.out.println("Deixe em branco e pressione ENTER para manter o valor atual.");

            String companyName = ConsoleUtil.readString("Razão Social [" + current.companyName() + "]: ");
            String tradeName = ConsoleUtil.readString("Nome Fantasia [" + (current.tradeName() != null ? current.tradeName() : "nenhum") + "] ('-' remove): ");
            String cnpj = ConsoleUtil.readString("CNPJ [" + current.cnpj() + "]: ");
            String email = ConsoleUtil.readString("E-mail [" + (current.email() != null ? current.email() : "nenhum") + "] ('-' remove): ");

            String finalCompany = companyName.isBlank() ? current.companyName() : companyName;
            String finalTrade = resolveOptionalEdit(tradeName, current.tradeName());
            String finalCnpj = cnpj.isBlank() ? current.cnpj() : cnpj;
            String finalEmail = resolveOptionalEdit(email, current.email());

            supplierService.update(id, finalCompany, finalTrade, finalCnpj, finalEmail);
            System.out.println("\nFornecedor atualizado com sucesso!");
        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
        }
        ConsoleUtil.pause();
    }

    private static void toggleActiveFlow() {
        listSuppliers();
        int id = ConsoleUtil.readInt("\nID do fornecedor para ativar/desativar: ");

        try {
            supplierService.toggleActive(id);
            System.out.println("\nStatus do fornecedor alterado com sucesso!");
        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
        }
        ConsoleUtil.pause();
    }

    private static void deleteSupplierFlow() {
        listSuppliers();
        int id = ConsoleUtil.readInt("\nID do fornecedor para excluir: ");
        String confirm = ConsoleUtil.readString("Confirma a exclusão do fornecedor #" + id + "? (S/N): ");
        if (!"S".equalsIgnoreCase(confirm)) {
            System.out.println("Exclusão cancelada.");
            ConsoleUtil.pause();
            return;
        }

        try {
            supplierService.delete(id);
            System.out.println("\nFornecedor excluído com sucesso!");
        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
        }
        ConsoleUtil.pause();
    }

    private static String resolveOptionalEdit(String input, String currentValue) {
        if ("-".equals(input)) return null;
        return input.isBlank() ? currentValue : input;
    }

    private static String truncate(String text, int max) {
        if (text == null) return "-";
        return text.length() <= max ? text : text.substring(0, max - 3) + "...";
    }
}