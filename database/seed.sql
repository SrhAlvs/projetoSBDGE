USE projetoSBDGE;

-- ==========================================================
-- 1. FUNCIONÁRIOS
-- ==========================================================
INSERT INTO employee (name, cpf, email, position, hire_date) VALUES
    ('Carlos Eduardo Silva', '11122233344', 'carlos.silva@sbdge.com.br', 'ADMINISTRATOR', '2024-02-10'),
    ('Fernanda Oliveira Souza', '22233344455', 'fernanda.souza@sbdge.com.br', 'MANAGER', '2024-05-15'),
    ('João Pedro Santos', '33344455566', 'joao.santos@sbdge.com.br', 'SALESPERSON', '2025-01-20'),
    ('Mariana Costa Lima', '44455566677', 'mariana.lima@sbdge.com.br', 'STOCK_CLERK', '2025-03-01'),
    ('Rafael Almeida Pereira', '55566677788', 'rafael.pereira@sbdge.com.br', 'MANAGER', '2025-08-12');
-- Observação: Rafael possui cargo MANAGER na empresa, mas perfil de sistema VIEWER (apenas consulta)

SELECT id_employee INTO @emp_admin FROM employee WHERE cpf = '11122233344';
SELECT id_employee INTO @emp_manager FROM employee WHERE cpf = '22233344455';
SELECT id_employee INTO @emp_salesperson FROM employee WHERE cpf = '33344455566';
SELECT id_employee INTO @emp_stock_clerk FROM employee WHERE cpf = '44455566677';
SELECT id_employee INTO @emp_viewer FROM employee WHERE cpf = '55566677788';


-- ==========================================================
-- 2. USUÁRIOS E VÍNCULO COM ROLES
--    Importante: os valores de password_hash abaixo são
--    provisórios e serão substituídos por hashes BCrypt
--    gerados pela aplicação Java no próximo passo.
-- ==========================================================
INSERT INTO user (employee_id, username, password_hash) VALUES
    (@emp_admin, 'admin', 'PENDENTE_HASH_BCRYPT'),
    (@emp_manager, 'fernanda', 'PENDENTE_HASH_BCRYPT'),
    (@emp_salesperson, 'joao', 'PENDENTE_HASH_BCRYPT'),
    (@emp_stock_clerk, 'mariana', 'PENDENTE_HASH_BCRYPT'),
    (@emp_viewer, 'rafael', 'PENDENTE_HASH_BCRYPT');

SELECT id_user INTO @user_admin FROM user WHERE username = 'admin';
SELECT id_user INTO @user_manager FROM user WHERE username = 'fernanda';
SELECT id_user INTO @user_salesperson FROM user WHERE username = 'joao';
SELECT id_user INTO @user_stock_clerk FROM user WHERE username = 'mariana';
SELECT id_user INTO @user_viewer FROM user WHERE username = 'rafael';

INSERT INTO user_role (user_id, role_id) VALUES
    (@user_admin, (SELECT id_role FROM role WHERE name = 'ADMIN')),
    (@user_manager, (SELECT id_role FROM role WHERE name = 'MANAGER')),
    (@user_salesperson, (SELECT id_role FROM role WHERE name = 'SALESPERSON')),
    (@user_stock_clerk, (SELECT id_role FROM role WHERE name = 'STOCK_CLERK')),
    (@user_viewer, (SELECT id_role FROM role WHERE name = 'VIEWER'));


-- ==========================================================
-- 3. CATEGORIAS E SUBCATEGORIAS (Autorrelacionamento)
-- ==========================================================
INSERT INTO category (name, description, parent_category_id) VALUES
    ('Informática', 'Equipamentos e acessórios de informática em geral.', NULL),
    ('Serviços Técnicos', 'Serviços de manutenção, suporte e configuração.', NULL);

SELECT id_category INTO @cat_informatica FROM category WHERE name = 'Informática';
SELECT id_category INTO @cat_servicos FROM category WHERE name = 'Serviços Técnicos';

INSERT INTO category (name, description, parent_category_id) VALUES
    ('Notebooks', 'Computadores portáteis para uso corporativo e pessoal.', @cat_informatica),
    ('Periféricos', 'Mouses, teclados, headsets e acessórios.', @cat_informatica),
    ('Monitores', 'Telas e monitores de alta definição.', @cat_informatica),
    ('Manutenção e Suporte', 'Formatação, limpeza interna e diagnóstico técnico.', @cat_servicos);

SELECT id_category INTO @cat_notebooks FROM category WHERE name = 'Notebooks';
SELECT id_category INTO @cat_perifericos FROM category WHERE name = 'Periféricos';
SELECT id_category INTO @cat_monitores FROM category WHERE name = 'Monitores';
SELECT id_category INTO @cat_manutencao FROM category WHERE name = 'Manutenção e Suporte';


-- ==========================================================
-- 4. FORNECEDORES
-- ==========================================================
INSERT INTO supplier (company_name, trade_name, cnpj, email) VALUES
    ('TechBrasil Distribuidora de Eletrônicos Ltda', 'TechBrasil Distribuidora', '12345678000190', 'contato@techbrasil.com.br'),
    ('Sul Informática Comércio e Importação S.A.', 'Sul Informática', '98765432000110', 'vendas@sulinformatica.com.br');

SELECT id_supplier INTO @sup_techbrasil FROM supplier WHERE cnpj = '12345678000190';
SELECT id_supplier INTO @sup_sulinfo FROM supplier WHERE cnpj = '98765432000110';


-- ==========================================================
-- 5. PRODUTOS E SERVIÇOS
--    Define @current_user_id para a trigger de auditoria
--    registrar o usuário 'admin' na tabela audit_log
-- ==========================================================
SET @current_user_id = @user_admin;

INSERT INTO product (category_id, supplier_id, name, description, sku, type, price) VALUES
    (@cat_notebooks, @sup_techbrasil, 'Notebook Dell Inspiron 15', 'Intel Core i5, 16GB RAM, SSD 512GB, Tela 15.6 Full HD.', 'NBK-000001', 'PRODUCT', 3499.90),
    (@cat_perifericos, @sup_sulinfo, 'Mouse Sem Fio Logitech M170', 'Mouse óptico sem fio com receptor USB.', 'MOU-000001', 'PRODUCT', 89.90),
    (@cat_perifericos, @sup_sulinfo, 'Teclado Mecânico Redragon Kumara', 'Switch marrom, padrão ABNT2, iluminação LED.', 'TEC-000001', 'PRODUCT', 249.90),
    (@cat_monitores, @sup_techbrasil, 'Monitor LG UltraGear 24 Polegadas', 'Painel IPS Full HD, 144Hz, 1ms.', 'MON-000001', 'PRODUCT', 949.90),
    (@cat_manutencao, NULL, 'Formatação e Instalação de Sistema Operacional', 'Backup de arquivos, instalação do sistema e drivers.', 'SRV-000001', 'SERVICE', 150.00),
    (@cat_manutencao, NULL, 'Manutenção Preventiva e Limpeza Interna', 'Limpeza interna completa e troca de pasta térmica.', 'SRV-000002', 'SERVICE', 120.00);

SELECT id_product INTO @prod_notebook FROM product WHERE sku = 'NBK-000001';
SELECT id_product INTO @prod_mouse FROM product WHERE sku = 'MOU-000001';
SELECT id_product INTO @prod_teclado FROM product WHERE sku = 'TEC-000001';
SELECT id_product INTO @prod_monitor FROM product WHERE sku = 'MON-000001';
SELECT id_product INTO @srv_formatacao FROM product WHERE sku = 'SRV-000001';
SELECT id_product INTO @srv_limpeza FROM product WHERE sku = 'SRV-000002';


-- ==========================================================
-- 6. ESTOQUE INICIAL (Apenas itens do tipo PRODUCT)
--    Define estoque mínimo e faz entrada via procedure para
--    registrar o histórico oficial em inventory_movement
-- ==========================================================
INSERT INTO inventory (product_id, quantity, minimum_inventory) VALUES
    (@prod_notebook, 0.000, 3.000),
    (@prod_mouse, 0.000, 10.000),
    (@prod_teclado, 0.000, 5.000),
    (@prod_monitor, 0.000, 5.000);

CALL sp_register_inventory_movement(@prod_notebook, @user_stock_clerk, NULL, 'ENTRY', 10.000, 'Carga inicial de estoque - Nota Fiscal #1001');
CALL sp_register_inventory_movement(@prod_mouse, @user_stock_clerk, NULL, 'ENTRY', 25.000, 'Carga inicial de estoque - Nota Fiscal #1002');
CALL sp_register_inventory_movement(@prod_teclado, @user_stock_clerk, NULL, 'ENTRY', 8.000, 'Carga inicial de estoque - Nota Fiscal #1002');
-- Monitor entra propositalmente abaixo do mínimo (2 <= 5) para testar vw_low_inventory_alert
CALL sp_register_inventory_movement(@prod_monitor, @user_stock_clerk, NULL, 'ENTRY', 2.000, 'Carga inicial de estoque - Nota Fiscal #1003');


-- ==========================================================
-- 7. CLIENTES (Pessoa Física e Pessoa Jurídica)
-- ==========================================================
INSERT INTO customer (name, cpf_cnpj, email) VALUES
    ('Ana Beatriz Ferreira', '66677788899', 'ana.ferreira@email.com'),
    ('Lucas Henrique Mendes', '77788899900', 'lucas.mendes@email.com'),
    ('Escritório Contábil Horizonte Ltda', '11223344000155', 'financeiro@horizonte.com.br');

SELECT id_customer INTO @cust_ana FROM customer WHERE cpf_cnpj = '66677788899';
SELECT id_customer INTO @cust_horizonte FROM customer WHERE cpf_cnpj = '11223344000155';


-- ==========================================================
-- 8. VENDA DE EXEMPLO CONCLUÍDA (Produtos + Serviço + Pagamento Dividido)
--    1x Notebook (3499.90) + 2x Mouse (179.80) + 1x Formatação (150.00)
--    Total calculado automaticamente pelas triggers = R$ 3.829,70
-- ==========================================================
INSERT INTO sale (customer_id, employee_id) VALUES (@cust_ana, @emp_salesperson);
SET @sale_1 = LAST_INSERT_ID();

-- unit_price omitido propositalmente para testar trg_sale_item_set_price
INSERT INTO sale_item (sale_id, product_id, quantity) VALUES
    (@sale_1, @prod_notebook, 1.000),
    (@sale_1, @prod_mouse, 2.000),
    (@sale_1, @srv_formatacao, 1.000);

-- Pagamento dividido: R$ 1.829,70 no PIX + R$ 2.000,00 no Cartão de Crédito
CALL sp_register_payment(@sale_1, @user_salesperson, 'PIX', 1829.70);
CALL sp_finalize_sale(@sale_1, @user_salesperson, 'CREDIT_CARD', 2000.00);

-- Limpa variável de sessão ao finalizar a carga
SET @current_user_id = NULL;