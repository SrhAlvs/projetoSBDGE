USE projetoSBDGE;

-- populando 'role'
-- o comando INSERT IGNORE tenta inserir os registros e, caso algum deles viole uma restrição UNIQUE (por exemplo, se 'ADMIN' já existir na tabela role), o MariaDB ignora o erro e não interrompe o script, pulando apenas o registro duplicado e inserindo os demais
INSERT IGNORE INTO role (name) VALUES
    ('ADMIN'),
    ('MANAGER'),
    ('SALESPERSON'),
    ('STOCK_CLERK'),
    ('VIEWER');


-- criando as roles
CREATE ROLE IF NOT EXISTS 'role_admin';
CREATE ROLE IF NOT EXISTS 'role_manager';
CREATE ROLE IF NOT EXISTS 'role_salesperson';
CREATE ROLE IF NOT EXISTS 'role_stock_clerk';
CREATE ROLE IF NOT EXISTS 'role_viewer';


-- CONCESSÃO DE PRIVILÉGIOS POR ROLE (GRANT/REVOKE)
-- por padrão, o MariaDB já nega qualquer privilégio que não esteja no GRANT

-- ADMIN: Controle total no banco projetoSBDGE
GRANT ALL PRIVILEGES ON projetoSBDGE.* TO 'role_admin' WITH GRANT OPTION;


-- MANAGER: Operação comercial, cadastros, estoque e cancelamentos
--          Sem gestão de usuários/roles e sem apagar logs
GRANT SELECT, INSERT, UPDATE ON projetoSBDGE.employee TO 'role_manager';
GRANT SELECT ON projetoSBDGE.user TO 'role_manager';
GRANT SELECT ON projetoSBDGE.role TO 'role_manager';
GRANT SELECT ON projetoSBDGE.user_role TO 'role_manager';

GRANT SELECT, INSERT, UPDATE, DELETE ON projetoSBDGE.category TO 'role_manager';
GRANT SELECT, INSERT, UPDATE, DELETE ON projetoSBDGE.supplier TO 'role_manager';
GRANT SELECT, INSERT, UPDATE, DELETE ON projetoSBDGE.product TO 'role_manager';
GRANT SELECT, INSERT, UPDATE ON projetoSBDGE.inventory TO 'role_manager';
GRANT SELECT, INSERT ON projetoSBDGE.inventory_movement TO 'role_manager';

GRANT SELECT, INSERT, UPDATE ON projetoSBDGE.customer TO 'role_manager';
GRANT SELECT, INSERT, UPDATE ON projetoSBDGE.sale TO 'role_manager';
GRANT SELECT, INSERT, UPDATE, DELETE ON projetoSBDGE.sale_item TO 'role_manager';
GRANT SELECT, INSERT, UPDATE ON projetoSBDGE.payment TO 'role_manager';

GRANT SELECT, INSERT ON projetoSBDGE.access_log TO 'role_manager';
GRANT SELECT, INSERT ON projetoSBDGE.audit_log TO 'role_manager';
GRANT SELECT, INSERT ON projetoSBDGE.operation_log TO 'role_manager';

GRANT EXECUTE ON PROCEDURE projetoSBDGE.sp_register_inventory_movement TO 'role_manager';
GRANT EXECUTE ON PROCEDURE projetoSBDGE.sp_register_payment TO 'role_manager';
GRANT EXECUTE ON PROCEDURE projetoSBDGE.sp_finalize_sale TO 'role_manager';
GRANT EXECUTE ON PROCEDURE projetoSBDGE.sp_cancel_sale TO 'role_manager';


-- SALESPERSON: Clientes, consulta de produtos, realização de vendas
--              Proibido excluir produtos ou mexer direto no estoque
GRANT SELECT ON projetoSBDGE.employee TO 'role_salesperson';
GRANT SELECT ON projetoSBDGE.user TO 'role_salesperson';
GRANT SELECT ON projetoSBDGE.category TO 'role_salesperson';
GRANT SELECT ON projetoSBDGE.product TO 'role_salesperson';
GRANT SELECT ON projetoSBDGE.inventory TO 'role_salesperson';

GRANT SELECT, INSERT, UPDATE ON projetoSBDGE.customer TO 'role_salesperson';
GRANT SELECT, INSERT, UPDATE ON projetoSBDGE.sale TO 'role_salesperson';
GRANT SELECT, INSERT, UPDATE, DELETE ON projetoSBDGE.sale_item TO 'role_salesperson';
GRANT SELECT, INSERT ON projetoSBDGE.payment TO 'role_salesperson';

GRANT INSERT ON projetoSBDGE.access_log TO 'role_salesperson';
GRANT INSERT ON projetoSBDGE.audit_log TO 'role_salesperson';
GRANT INSERT ON projetoSBDGE.operation_log TO 'role_salesperson';

-- permissões de estoque apenas indiretas (via sp_finalize_sale)
GRANT UPDATE ON projetoSBDGE.inventory TO 'role_salesperson'; -- SELECT já tá mais em cima
GRANT INSERT ON projetoSBDGE.inventory_movement TO 'role_salesperson';

GRANT EXECUTE ON PROCEDURE projetoSBDGE.sp_register_payment TO 'role_salesperson';
GRANT EXECUTE ON PROCEDURE projetoSBDGE.sp_finalize_sale TO 'role_salesperson';

-- exemplo explícito exigido nos slides
GRANT DELETE ON projetoSBDGE.product TO 'role_salesperson';
REVOKE DELETE ON projetoSBDGE.product FROM 'role_salesperson';


-- STOCK_CLERK: Consulta e movimentação de estoque
GRANT SELECT ON projetoSBDGE.user TO 'role_stock_clerk';
GRANT SELECT ON projetoSBDGE.category TO 'role_stock_clerk';
GRANT SELECT ON projetoSBDGE.supplier TO 'role_stock_clerk';
GRANT SELECT ON projetoSBDGE.product TO 'role_stock_clerk';
GRANT SELECT, INSERT, UPDATE ON projetoSBDGE.inventory TO 'role_stock_clerk';
GRANT SELECT, INSERT ON projetoSBDGE.inventory_movement TO 'role_stock_clerk';

GRANT INSERT ON projetoSBDGE.access_log TO 'role_stock_clerk';
GRANT INSERT ON projetoSBDGE.operation_log TO 'role_stock_clerk';

GRANT EXECUTE ON PROCEDURE projetoSBDGE.sp_register_inventory_movement TO 'role_stock_clerk';


-- VIEWER: Apenas leitura (relatórios e consultas)
GRANT SELECT ON projetoSBDGE.category TO 'role_viewer';
GRANT SELECT ON projetoSBDGE.supplier TO 'role_viewer';
GRANT SELECT ON projetoSBDGE.product TO 'role_viewer';
GRANT SELECT ON projetoSBDGE.inventory TO 'role_viewer';
GRANT SELECT ON projetoSBDGE.customer TO 'role_viewer';
GRANT SELECT ON projetoSBDGE.sale TO 'role_viewer';
GRANT SELECT ON projetoSBDGE.sale_item TO 'role_viewer';
GRANT SELECT ON projetoSBDGE.payment TO 'role_viewer';
GRANT SELECT ON projetoSBDGE.employee TO 'role_viewer';

GRANT INSERT ON projetoSBDGE.access_log TO 'role_viewer';
GRANT INSERT ON projetoSBDGE.operation_log TO 'role_viewer';


-- USUÁRIOS DE CONEXÃO DO MARIADB VINCULADOS ÀS ROLES
-- (para o Java conectar usando o perfil do usuário logado)
CREATE USER IF NOT EXISTS 'sbdge_admin'@'localhost' IDENTIFIED BY 'Admin@2026';
CREATE USER IF NOT EXISTS 'sbdge_manager'@'localhost' IDENTIFIED BY 'Manager@2026';
CREATE USER IF NOT EXISTS 'sbdge_salesperson'@'localhost' IDENTIFIED BY 'Salesperson@2026';
CREATE USER IF NOT EXISTS 'sbdge_stock_clerk'@'localhost' IDENTIFIED BY 'StockClerk@2026';
CREATE USER IF NOT EXISTS 'sbdge_viewer'@'localhost' IDENTIFIED BY 'Viewer@2026';

GRANT 'role_admin' TO 'sbdge_admin'@'localhost';
GRANT 'role_manager' TO 'sbdge_manager'@'localhost';
GRANT 'role_salesperson' TO 'sbdge_salesperson'@'localhost';
GRANT 'role_stock_clerk' TO 'sbdge_stock_clerk'@'localhost';
GRANT 'role_viewer' TO 'sbdge_viewer'@'localhost';

-- ativa automaticamente a role assim que o usuário conecta no MariaDB
SET DEFAULT ROLE 'role_admin' FOR 'sbdge_admin'@'localhost';
SET DEFAULT ROLE 'role_manager' FOR 'sbdge_manager'@'localhost';
SET DEFAULT ROLE 'role_salesperson' FOR 'sbdge_salesperson'@'localhost';
SET DEFAULT ROLE 'role_stock_clerk' FOR 'sbdge_stock_clerk'@'localhost';
SET DEFAULT ROLE 'role_viewer' FOR 'sbdge_viewer'@'localhost';

FLUSH PRIVILEGES;