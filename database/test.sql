USE projetoSBDGE;

-- 1. Conferir todas as views populadas
SELECT * FROM vw_product_catalog;
SELECT * FROM vw_low_inventory_alert;        -- Deve exibir o Monitor LG (2 <= 5)
SELECT * FROM vw_inventory_movement_history; -- Deve exibir 4 entradas + 2 saídas da venda #1 (sem o serviço!)
SELECT * FROM vw_sale_summary;               -- Total 3829.70, Pago 3829.70, Saldo 0.00, Status COMPLETED
SELECT * FROM vw_sale_detailed_items;
SELECT * FROM vw_audit_history;              -- Inserções dos 6 produtos + finalização da venda #1
SELECT * FROM vw_operation_log_history;      -- Registro do pagamento + finalização da venda #1

-- 2. Testar bloqueio de estoque para SERVICE (deve retornar erro 45000)
-- CALL sp_register_inventory_movement(
--     (SELECT id_product FROM product WHERE sku = 'SRV-000001'),
--     (SELECT id_user FROM user WHERE username = 'mariana'),
--     NULL, 'ENTRY', 1.000, 'Teste indevido em serviço'
-- );

-- 3. Testar auditoria de UPDATE em produto (como exigido nos slides)
SET @current_user_id = (SELECT id_user FROM user WHERE username = 'admin');
UPDATE product SET price = 3599.90 WHERE sku = 'NBK-000001';
SET @current_user_id = NULL;
SELECT * FROM vw_audit_history ORDER BY id_audit_log DESC LIMIT 1;