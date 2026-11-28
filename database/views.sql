USE projetoSBDGE;

-- ==========================================================
-- 1. CATÁLOGO DE PRODUTOS E SERVIÇOS
--    Traz categoria (e categoria-pai), fornecedor e estoque atual
--    (Serviços exibem NULL na quantidade de estoque)
-- ==========================================================
CREATE OR REPLACE VIEW vw_product_catalog AS
SELECT
    p.id_product,
    p.sku,
    p.name AS product_name,
    p.type,
    c.name AS category_name,
    pc.name AS parent_category_name,
    COALESCE(s.trade_name, s.company_name) AS supplier_name,
    p.price,
    CASE
        WHEN p.type = 'SERVICE' THEN NULL
        ELSE COALESCE(i.quantity, 0.000)
        END AS stock_quantity,
    CASE
        WHEN p.type = 'SERVICE' THEN NULL
        ELSE COALESCE(i.minimum_inventory, 0.000)
        END AS minimum_inventory,
    CASE
        WHEN p.type = 'SERVICE' THEN 'NOT_APPLICABLE'
        WHEN COALESCE(i.quantity, 0.000) = 0 THEN 'OUT_OF_STOCK'
        WHEN COALESCE(i.quantity, 0.000) <= COALESCE(i.minimum_inventory, 0.000) THEN 'LOW_STOCK'
        ELSE 'AVAILABLE'
        END AS stock_status,
    p.is_active
FROM product p
         INNER JOIN category c ON c.id_category = p.category_id
         LEFT JOIN category pc ON pc.id_category = c.parent_category_id
         LEFT JOIN supplier s ON s.id_supplier = p.supplier_id
         LEFT JOIN inventory i ON i.product_id = p.id_product;


-- ==========================================================
-- 2. ALERTA DE ESTOQUE BAIXO OU ZERADO
--    Considera apenas itens ativos do tipo PRODUCT
-- ==========================================================
CREATE OR REPLACE VIEW vw_low_inventory_alert AS
SELECT
    p.id_product,
    p.sku,
    p.name AS product_name,
    c.name AS category_name,
    COALESCE(s.trade_name, s.company_name) AS supplier_name,
    i.quantity AS current_quantity,
    i.minimum_inventory,
    (i.minimum_inventory - i.quantity) AS missing_quantity,
    i.updated_at AS last_stock_update
FROM product p
         INNER JOIN inventory i ON i.product_id = p.id_product
         INNER JOIN category c ON c.id_category = p.category_id
         LEFT JOIN supplier s ON s.id_supplier = p.supplier_id
WHERE p.type = 'PRODUCT'
  AND p.is_active = TRUE
  AND i.quantity <= i.minimum_inventory;


-- ==========================================================
-- 3. HISTÓRICO DE MOVIMENTAÇÕES DE ESTOQUE
--    Atende ao relatório/histórico do perfil STOCK_CLERK e MANAGER
-- ==========================================================
CREATE OR REPLACE VIEW vw_inventory_movement_history AS
SELECT
    im.id_inventory_movement,
    im.created_at,
    im.type AS movement_type,
    p.id_product,
    p.sku,
    p.name AS product_name,
    im.quantity,
    im.sale_id,
    u.username AS performed_by,
    im.reason
FROM inventory_movement im
         INNER JOIN product p ON p.id_product = im.product_id
         INNER JOIN user u ON u.id_user = im.user_id;


-- ==========================================================
-- 4. RESUMO DE VENDAS (Cabeçalho + Totais de Itens e Pagamentos)
--    Usa subconsultas escalares para evitar multiplicação de linhas
--    ao combinar sale_item (1:N) com payment (1:N)
-- ==========================================================
CREATE OR REPLACE VIEW vw_sale_summary AS
SELECT
    s.id_sale,
    s.sale_date,
    s.status,
    COALESCE(c.name, 'UNIDENTIFIED_CUSTOMER') AS customer_name,
    c.cpf_cnpj AS customer_document,
    e.name AS salesperson_name,
    (
        SELECT COUNT(*)
        FROM sale_item si
        WHERE si.sale_id = s.id_sale
    ) AS item_count,
    s.total_amount,
    (
        SELECT COALESCE(SUM(pay.amount), 0.00)
        FROM payment pay
        WHERE pay.sale_id = s.id_sale
          AND pay.status = 'APPROVED'
    ) AS total_paid,
    GREATEST(
            s.total_amount - (
                SELECT COALESCE(SUM(pay.amount), 0.00)
                FROM payment pay
                WHERE pay.sale_id = s.id_sale
                  AND pay.status = 'APPROVED'
            ),
            0.00
    ) AS remaining_balance
FROM sale s
         LEFT JOIN customer c ON c.id_customer = s.customer_id
         INNER JOIN employee e ON e.id_employee = s.employee_id;


-- ==========================================================
-- 5. ITENS DETALHADOS DAS VENDAS
--    Permite consultar o extrato completo de produtos/serviços por venda
-- ==========================================================
CREATE OR REPLACE VIEW vw_sale_detailed_items AS
SELECT
    si.id_sale_item,
    si.sale_id,
    s.sale_date,
    s.status AS sale_status,
    p.id_product,
    p.sku,
    p.name AS product_name,
    p.type AS product_type,
    c.name AS category_name,
    si.quantity,
    si.unit_price,
    si.subtotal
FROM sale_item si
         INNER JOIN sale s ON s.id_sale = si.sale_id
         INNER JOIN product p ON p.id_product = si.product_id
         INNER JOIN category c ON c.id_category = p.category_id;


-- ==========================================================
-- 6. TRILHA DE AUDITORIA LEGÍVEL
--    Exibe quem alterou, tabela, registro, valor antigo e valor novo
-- ==========================================================
CREATE OR REPLACE VIEW vw_audit_history AS
SELECT
    al.id_audit_log,
    al.created_at,
    COALESCE(u.username, 'SYSTEM') AS username,
    COALESCE(e.name, 'SYSTEM') AS employee_name,
    al.operation,
    al.table_name,
    al.record_id,
    al.old_value,
    al.new_value
FROM audit_log al
         LEFT JOIN user u ON u.id_user = al.user_id
         LEFT JOIN employee e ON e.id_employee = u.employee_id;


-- ==========================================================
-- 7. HISTÓRICO DE LOGS DE OPERAÇÕES
--    Exibe sucessos, erros, rollbacks e permissões negadas
-- ==========================================================
CREATE OR REPLACE VIEW vw_operation_log_history AS
SELECT
    ol.id_operation_log,
    ol.created_at,
    COALESCE(u.username, 'SYSTEM') AS username,
    ol.operation,
    ol.result,
    ol.description
FROM operation_log ol
         LEFT JOIN user u ON u.id_user = ol.user_id;


-- ==========================================================
-- 8. PERMISSÕES DE LEITURA DAS VIEWS POR ROLE
--    (role_admin já possui ALL PRIVILEGES em projetoSBDGE.*)
-- ==========================================================

-- MANAGER: acesso a todos os relatórios, auditoria e logs
GRANT SELECT ON projetoSBDGE.vw_product_catalog TO 'role_manager';
GRANT SELECT ON projetoSBDGE.vw_low_inventory_alert TO 'role_manager';
GRANT SELECT ON projetoSBDGE.vw_inventory_movement_history TO 'role_manager';
GRANT SELECT ON projetoSBDGE.vw_sale_summary TO 'role_manager';
GRANT SELECT ON projetoSBDGE.vw_sale_detailed_items TO 'role_manager';
GRANT SELECT ON projetoSBDGE.vw_audit_history TO 'role_manager';
GRANT SELECT ON projetoSBDGE.vw_operation_log_history TO 'role_manager';

-- SALESPERSON: catálogo e consultas de vendas
GRANT SELECT ON projetoSBDGE.vw_product_catalog TO 'role_salesperson';
GRANT SELECT ON projetoSBDGE.vw_sale_summary TO 'role_salesperson';
GRANT SELECT ON projetoSBDGE.vw_sale_detailed_items TO 'role_salesperson';

-- STOCK_CLERK: catálogo, alertas de reposição e histórico de movimentações
GRANT SELECT ON projetoSBDGE.vw_product_catalog TO 'role_stock_clerk';
GRANT SELECT ON projetoSBDGE.vw_low_inventory_alert TO 'role_stock_clerk';
GRANT SELECT ON projetoSBDGE.vw_inventory_movement_history TO 'role_stock_clerk';

-- VIEWER: catálogo, alertas de estoque e relatórios de vendas (sem auditoria/logs)
GRANT SELECT ON projetoSBDGE.vw_product_catalog TO 'role_viewer';
GRANT SELECT ON projetoSBDGE.vw_low_inventory_alert TO 'role_viewer';
GRANT SELECT ON projetoSBDGE.vw_sale_summary TO 'role_viewer';
GRANT SELECT ON projetoSBDGE.vw_sale_detailed_items TO 'role_viewer';

FLUSH PRIVILEGES;