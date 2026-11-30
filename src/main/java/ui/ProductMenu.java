package ui;

import dao.ProductDAO;
import exception.BusinessException;
import service.ProductService;
import util.ConsoleUtil;

import java.math.BigDecimal;
import java.util.List;

/*
* Oferece gestão completa de Produtos/Serviços
* (incluindo edição de preço que dispara a auditoria em JSON)
*  e um submenu dedicado para Categorias e Subcategorias.
* */
public class ProductMenu {

    private static final ProductService productService = new ProductService();

    public static void showMenu() {
        boolean back = false;
        while (!back) {
            ConsoleUtil.printHeader("GESTÃO DE PRODUTOS E CATEGORIAS");
            System.out.println("[1] Listar Catálogo de Produtos e Serviços");
            System.out.println("[2] Cadastrar Produto / Serviço");
            System.out.println("[3] Editar Produto / Alterar Preço");
            System.out.println("[4] Ativar / Desativar Produto");
            System.out.println("[5] Excluir Produto / Serviço");
            System.out.println("[6] Gerenciar Categorias e Subcategorias");
            System.out.println("[0] Voltar");

            int option = ConsoleUtil.readMenuOption("\nEscolha uma opção: ");
            if (option == 0) {
                back = true;
                continue;
            }

            ConsoleUtil.runCancellable(() -> {
                switch (option) {
                    case 1 -> { ReportMenu.showProductCatalog(false); ConsoleUtil.pause(); }
                    case 2 -> createProductFlow();
                    case 3 -> updateProductFlow();
                    case 4 -> toggleProductActiveFlow();
                    case 5 -> deleteProductFlow();
                    case 6 -> showCategoryMenu();
                    default -> System.out.println("Opção inválida.");
                }
            });
        }
    }

    private static void createProductFlow() {
        ConsoleUtil.printHeader("CADASTRAR PRODUTO OU SERVIÇO");
        System.out.println("Tipo do item:");
        System.out.println("[1] Produto Físico (PRODUCT - controla estoque)");
        System.out.println("[2] Serviço (SERVICE - sem estoque)");
        int typeOpt = ConsoleUtil.readInt("Escolha o tipo: ");
        String type = switch (typeOpt) {
            case 1 -> "PRODUCT";
            case 2 -> "SERVICE";
            default -> null;
        };
        if (type == null) {
            System.out.println("Tipo inválido.");
            ConsoleUtil.pause();
            return;
        }

        listCategories();
        int categoryId = ConsoleUtil.readInt("\nID da categoria: ");

        SupplierMenu.listSuppliers();
        Integer supplierId = ConsoleUtil.readOptionalInt("\nID do fornecedor (ou ENTER para nenhum): ");

        String name = ConsoleUtil.readRequiredString("Nome do item: ");
        String description = ConsoleUtil.readString("Descrição (opcional - ENTER para pular): ");
        String sku = ConsoleUtil.readRequiredString("Código SKU (ex.: NBK-000002): ");
        BigDecimal price = ConsoleUtil.readBigDecimal("Preço de venda (R$): ");

        BigDecimal minInventory = null;
        if ("PRODUCT".equals(type)) {
            minInventory = ConsoleUtil.readBigDecimal("Estoque mínimo para alerta (ex.: 5): ");
        }

        try {
            int id = productService.createProduct(categoryId, supplierId, name, description, sku, type, price, minInventory);
            System.out.println("\n" + ("PRODUCT".equals(type) ? "Produto" : "Serviço") + " cadastrado com sucesso! ID: " + id);
            if ("PRODUCT".equals(type)) {
                System.out.println("Registro de estoque inicial (0 un.) criado automaticamente. Use o módulo Estoque para dar entrada.");
            }
        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
        }
        ConsoleUtil.pause();
    }

    private static void updateProductFlow() {
        ReportMenu.showProductCatalog(false);
        int id = ConsoleUtil.readInt("\nID do produto/serviço para editar: ");

        try {
            ProductDAO.ProductRow current = productService.findProductById(id);
            ConsoleUtil.printDivider();
            System.out.println("Editando [" + current.type() + "] " + current.name() + " (SKU: " + current.sku() + ")");
            System.out.println("Deixe em branco e pressione ENTER para manter o valor atual.");

            listCategories();
            Integer newCat = ConsoleUtil.readOptionalInt("\nID da categoria [" + current.categoryId() + "]: ");

            SupplierMenu.listSuppliers();
            String currentSup = current.supplierId() != null ? String.valueOf(current.supplierId()) : "nenhum";
            String supInput = ConsoleUtil.readString("\nID do fornecedor [" + currentSup + "] ('-' remove): ");

            Integer finalSupplierId;
            if ("-".equals(supInput)) {
                finalSupplierId = null;
            } else if (supInput.isBlank()) {
                finalSupplierId = current.supplierId();
            } else {
                try {
                    finalSupplierId = Integer.parseInt(supInput);
                } catch (NumberFormatException e) {
                    System.out.println("ID de fornecedor inválido.");
                    ConsoleUtil.pause();
                    return;
                }
            }

            String name = ConsoleUtil.readString("Nome [" + current.name() + "]: ");
            String desc = ConsoleUtil.readString("Descrição [" + (current.description() != null ? current.description() : "nenhuma") + "] ('-' remove): ");
            String sku = ConsoleUtil.readString("SKU [" + current.sku() + "]: ");
            String priceInput = ConsoleUtil.readString("Preço [" + current.price() + "]: ");

            BigDecimal finalPrice = current.price();
            if (!priceInput.isBlank()) {
                try {
                    finalPrice = new BigDecimal(priceInput.replace(",", "."));
                } catch (NumberFormatException e) {
                    System.out.println("Preço inválido.");
                    ConsoleUtil.pause();
                    return;
                }
            }

            int finalCategoryId = newCat != null ? newCat : current.categoryId();
            String finalName = name.isBlank() ? current.name() : name;
            String finalDesc = "-".equals(desc) ? null : (desc.isBlank() ? current.description() : desc);
            String finalSku = sku.isBlank() ? current.sku() : sku;

            productService.updateProduct(id, finalCategoryId, finalSupplierId, finalName, finalDesc, finalSku, finalPrice);
            System.out.println("\nItem atualizado com sucesso! Alteração registrada na trilha de auditoria (audit_log).");
        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
        }
        ConsoleUtil.pause();
    }

    private static void toggleProductActiveFlow() {
        ReportMenu.showProductCatalog(false);
        int id = ConsoleUtil.readInt("\nID do produto/serviço para ativar/desativar: ");

        try {
            productService.toggleProductActive(id);
            System.out.println("\nStatus alterado com sucesso!");
        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
        }
        ConsoleUtil.pause();
    }

    private static void deleteProductFlow() {
        ReportMenu.showProductCatalog(false);
        int id = ConsoleUtil.readInt("\nID do produto/serviço para excluir: ");
        String confirm = ConsoleUtil.readString("Confirma a exclusão do item #" + id + "? (S/N): ");
        if (!"S".equalsIgnoreCase(confirm)) {
            System.out.println("Exclusão cancelada.");
            ConsoleUtil.pause();
            return;
        }

        try {
            productService.deleteProduct(id);
            System.out.println("\nItem excluído com sucesso!");
        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
        }
        ConsoleUtil.pause();
    }

    // ==========================================================
    // SUBMENU DE CATEGORIAS
    // ==========================================================
    private static void showCategoryMenu() {
        boolean back = false;
        while (!back) {
            ConsoleUtil.printHeader("GESTÃO DE CATEGORIAS");
            System.out.println("[1] Listar Categorias e Subcategorias");
            System.out.println("[2] Cadastrar Categoria");
            System.out.println("[3] Editar Categoria");
            System.out.println("[4] Excluir Categoria");
            System.out.println("[0] Voltar");

            int option = ConsoleUtil.readMenuOption("\nEscolha uma opção: ");
            if (option == 0) {
                back = true;
                continue;
            }

            ConsoleUtil.runCancellable(() -> {
                switch (option) {
                    case 1 -> { listCategories(); ConsoleUtil.pause(); }
                    case 2 -> createCategoryFlow();
                    case 3 -> updateCategoryFlow();
                    case 4 -> deleteCategoryFlow();
                    default -> System.out.println("Opção inválida.");
                }
            });
        }
    }

    public static void listCategories() {
        ConsoleUtil.printHeader("CATEGORIAS CADASTRADAS");
        try {
            List<ProductDAO.CategoryRow> rows = productService.listCategories();
            if (rows.isEmpty()) {
                System.out.println("Nenhuma categoria cadastrada.");
                return;
            }

            System.out.printf("%-4s | %-25s | %-22s | %-30s%n", "ID", "CATEGORIA", "CATEGORIA-PAI", "DESCRIÇÃO");
            ConsoleUtil.printDivider();
            for (ProductDAO.CategoryRow c : rows) {
                System.out.printf("%-4d | %-25s | %-22s | %-30s%n",
                        c.idCategory(),
                        truncate(c.name(), 25),
                        c.parentCategoryName() != null ? truncate(c.parentCategoryName(), 22) : "(Principal)",
                        c.description() != null ? truncate(c.description(), 30) : "-");
            }
        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
        }
    }

    private static void createCategoryFlow() {
        ConsoleUtil.printHeader("CADASTRAR CATEGORIA");
        listCategories();
        ConsoleUtil.printDivider();

        String name = ConsoleUtil.readRequiredString("Nome da categoria: ");
        String description = ConsoleUtil.readString("Descrição (opcional - ENTER para pular): ");
        Integer parentId = ConsoleUtil.readOptionalInt("ID da categoria-pai (ou ENTER para categoria principal): ");

        try {
            int id = productService.createCategory(name, description, parentId);
            System.out.println("\nCategoria cadastrada com sucesso! ID: " + id);
        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
        }
        ConsoleUtil.pause();
    }

    private static void updateCategoryFlow() {
        listCategories();
        int id = ConsoleUtil.readInt("\nID da categoria para editar: ");

        try {
            ProductDAO.CategoryRow current = productService.findCategoryById(id);
            ConsoleUtil.printDivider();
            System.out.println("Deixe em branco e pressione ENTER para manter o valor atual.");

            String name = ConsoleUtil.readString("Nome [" + current.name() + "]: ");
            String desc = ConsoleUtil.readString("Descrição [" + (current.description() != null ? current.description() : "nenhuma") + "] ('-' remove): ");
            String currentParent = current.parentCategoryId() != null ? String.valueOf(current.parentCategoryId()) : "principal";
            String parentInput = ConsoleUtil.readString("ID da categoria-pai [" + currentParent + "] ('-' torna principal): ");

            Integer finalParent;
            if ("-".equals(parentInput)) {
                finalParent = null;
            } else if (parentInput.isBlank()) {
                finalParent = current.parentCategoryId();
            } else {
                try {
                    finalParent = Integer.parseInt(parentInput);
                } catch (NumberFormatException e) {
                    System.out.println("ID de categoria-pai inválido.");
                    ConsoleUtil.pause();
                    return;
                }
            }

            String finalName = name.isBlank() ? current.name() : name;
            String finalDesc = "-".equals(desc) ? null : (desc.isBlank() ? current.description() : desc);

            productService.updateCategory(id, finalName, finalDesc, finalParent);
            System.out.println("\nCategoria atualizada com sucesso!");
        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
        }
        ConsoleUtil.pause();
    }

    private static void deleteCategoryFlow() {
        listCategories();
        int id = ConsoleUtil.readInt("\nID da categoria para excluir: ");
        String confirm = ConsoleUtil.readString("Confirma a exclusão da categoria #" + id + "? (S/N): ");
        if (!"S".equalsIgnoreCase(confirm)) {
            System.out.println("Exclusão cancelada.");
            ConsoleUtil.pause();
            return;
        }

        try {
            productService.deleteCategory(id);
            System.out.println("\nCategoria excluída com sucesso!");
        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
        }
        ConsoleUtil.pause();
    }

    private static String truncate(String text, int max) {
        if (text == null) return "-";
        return text.length() <= max ? text : text.substring(0, max - 3) + "...";
    }
}