package ui;

import config.SessionContext;
import dao.CustomerDAO;
import exception.BusinessException;
import service.CustomerService;
import util.ConsoleUtil;

import java.util.List;

/*
* Permite listar, cadastrar, editar (pressionar ENTER mantém o valor atual)
* e excluir clientes (somente ADMIN, respeitando ON DELETE RESTRICT caso o cliente já tenha vendas).
* */
public class CustomerMenu {

    private static final CustomerService customerService = new CustomerService();

    public static void showMenu() {
        boolean back = false;
        while (!back) {
            ConsoleUtil.printHeader("GESTÃO DE CLIENTES");
            System.out.println("[1] Listar Clientes");
            System.out.println("[2] Cadastrar Cliente");
            System.out.println("[3] Editar Cliente");
            if ("ADMIN".equals(SessionContext.getRoleName())) {
                System.out.println("[4] Excluir Cliente");
            }
            System.out.println("[0] Voltar");

            int option = ConsoleUtil.readMenuOption("\nEscolha uma opção: ");
            if (option == 0) {
                back = true;
                continue;
            }

            ConsoleUtil.runCancellable(() -> {
                switch (option) {
                    case 1 -> { listCustomers(); ConsoleUtil.pause(); }
                    case 2 -> createCustomerFlow();
                    case 3 -> updateCustomerFlow();
                    case 4 -> deleteCustomerFlow();
                    default -> System.out.println("Opção inválida.");
                }
            });
        }
    }

    public static void listCustomers() {
        ConsoleUtil.printHeader("CLIENTES CADASTRADOS");
        try {
            List<CustomerDAO.CustomerRow> rows = customerService.listAll();
            if (rows.isEmpty()) {
                System.out.println("Nenhum cliente cadastrado.");
                return;
            }

            System.out.printf("%-4s | %-30s | %-16s | %-30s%n", "ID", "NOME", "CPF / CNPJ", "E-MAIL");
            ConsoleUtil.printDivider();
            for (CustomerDAO.CustomerRow c : rows) {
                System.out.printf("%-4d | %-30s | %-16s | %-30s%n",
                        c.idCustomer(),
                        truncate(c.name(), 30),
                        c.cpfCnpj(),
                        c.email() != null ? truncate(c.email(), 30) : "-");
            }
        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
        }
    }

    private static void createCustomerFlow() {
        ConsoleUtil.printHeader("CADASTRAR CLIENTE");
        String name = ConsoleUtil.readRequiredString("Nome / Razão Social: ");
        String cpfCnpj = ConsoleUtil.readRequiredString("CPF (11 dígitos) ou CNPJ (14 dígitos): ");
        String email = ConsoleUtil.readString("E-mail (opcional - ENTER para pular): ");

        try {
            int id = customerService.create(name, cpfCnpj, email);
            System.out.println("\nCliente cadastrado com sucesso! ID: " + id);
        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
        }
        ConsoleUtil.pause();
    }

    private static void updateCustomerFlow() {
        listCustomers();
        int id = ConsoleUtil.readInt("\nID do cliente para editar: ");

        try {
            CustomerDAO.CustomerRow current = customerService.findById(id);
            ConsoleUtil.printDivider();
            System.out.println("Deixe em branco e pressione ENTER para manter o valor atual.");

            String name = ConsoleUtil.readString("Nome [" + current.name() + "]: ");
            String cpfCnpj = ConsoleUtil.readString("CPF/CNPJ [" + current.cpfCnpj() + "]: ");
            String currentEmail = current.email() != null ? current.email() : "nenhum";
            String email = ConsoleUtil.readString("E-mail [" + currentEmail + "] (digite '-' para remover): ");

            String finalName = name.isBlank() ? current.name() : name;
            String finalDoc = cpfCnpj.isBlank() ? current.cpfCnpj() : cpfCnpj;
            String finalEmail;
            if ("-".equals(email)) {
                finalEmail = null;
            } else if (email.isBlank()) {
                finalEmail = current.email();
            } else {
                finalEmail = email;
            }

            customerService.update(id, finalName, finalDoc, finalEmail);
            System.out.println("\nCliente atualizado com sucesso!");
        } catch (BusinessException e) {
            System.out.println("\n[ERRO] " + e.getMessage());
        }
        ConsoleUtil.pause();
    }

    private static void deleteCustomerFlow() {
        listCustomers();
        int id = ConsoleUtil.readInt("\nID do cliente para excluir: ");
        String confirm = ConsoleUtil.readString("Confirma a exclusão do cliente #" + id + "? (S/N): ");
        if (!"S".equalsIgnoreCase(confirm)) {
            System.out.println("Exclusão cancelada.");
            ConsoleUtil.pause();
            return;
        }

        try {
            customerService.delete(id);
            System.out.println("\nCliente excluído com sucesso!");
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