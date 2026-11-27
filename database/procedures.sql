USE projetoSBDGE;


-- ==========================================================
--      MOVIMENTAÇÃO DE ESTOQUE (Entrada, Saída, Ajustes)
--              Bloqueia itens do tipo SERVICE
-- ==========================================================
CREATE PROCEDURE sp_register_inventory_movement( -- parâmetro que precisa passar
    IN p_product_id INT UNSIGNED,
    IN p_user_id INT UNSIGNED,
    IN p_sale_id INT UNSIGNED, -- aceita NULL para entradas de fornecedor
    IN p_type ENUM('ENTRY', 'EXIT', 'ADJUSTMENT_IN', 'ADJUSTMENT_OUT'),
    IN p_quantity DECIMAL(12,3),
    IN p_reason VARCHAR(255)
)
BEGIN -- v_ de variável (local da procedure)
    DECLARE v_product_type ENUM('PRODUCT', 'SERVICE');
    DECLARE v_is_active BOOLEAN;
    DECLARE v_current_quantity DECIMAL(12,3);
    DECLARE v_new_quantity DECIMAL(12,3);

    -- esse próximo funciona como um bloco catch global
    -- se qualquer erro acontecer dentro da procedure
    -- (inclusive os disparados propositalmente)
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
        BEGIN
            ROLLBACK; -- desfaz tudo que foi feito desde o START TRANSACTION
            RESIGNAL; -- repassa a mensagem de erro para o Java saber o que houve
        END;

    -- código 45000 é o padrão para erros definidos pelo usuário
    IF p_quantity IS NULL OR p_quantity <= 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'A quantidade da movimentação deve ser maior que zero.';
    END IF;

    START TRANSACTION;

    -- verifica se o produto existe e qual seu tipo
    SELECT type, is_active
    INTO v_product_type, v_is_active
    FROM product
    WHERE id_product = p_product_id;

    IF v_product_type IS NULL THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Produto não encontrado.';
    END IF;

    IF v_product_type = 'SERVICE' THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Serviços não possuem controle nem movimentação de estoque.';
    END IF;

    -- bloqueia o registro de estoque para leitura/atualização segura
    SELECT quantity
    INTO v_current_quantity
    FROM inventory
    WHERE product_id = p_product_id
        FOR UPDATE;

    -- se ainda não existe registro em inventory, cria apenas se for entrada
    IF v_current_quantity IS NULL THEN
        IF p_type IN ('ENTRY', 'ADJUSTMENT_IN') THEN
            INSERT INTO inventory (product_id, quantity, minimum_inventory)
            VALUES (p_product_id, 0.000, 0.000);
            SET v_current_quantity = 0.000;
        ELSE
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'Estoque insuficiente: produto sem saldo cadastrado.';
        END IF;
    END IF;

    -- calcula novo saldo
    IF p_type IN ('ENTRY', 'ADJUSTMENT_IN') THEN
        SET v_new_quantity = v_current_quantity + p_quantity;
    ELSE
        IF v_current_quantity < p_quantity THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'Estoque insuficiente para realizar a saída.';
        END IF;
        SET v_new_quantity = v_current_quantity - p_quantity;
    END IF;

    -- atualiza saldo e registra histórico
    UPDATE inventory
    SET quantity = v_new_quantity
    WHERE product_id = p_product_id;

    INSERT INTO inventory_movement (
        product_id,
        user_id,
        sale_id,
        type,
        quantity,
        reason
    )
    VALUES (
        p_product_id,
        p_user_id,
        p_sale_id,
        p_type,
        p_quantity,
        p_reason
        );

    COMMIT;
END;


-- ===========================================================
--          REGISTRAR PAGAMENTO PARCIAL OU INTEGRAL
-- Permite pagar uma venda em várias formas (ex: PIX + Cartão)
-- ===========================================================
CREATE PROCEDURE sp_register_payment(
    IN p_sale_id INT UNSIGNED,
    IN p_user_id INT UNSIGNED,
    IN p_payment_method ENUM('CASH', 'PIX', 'CREDIT_CARD', 'DEBIT_CARD', 'BANK_TRANSFER'),
    IN p_amount DECIMAL(14,2)
)
BEGIN
    DECLARE v_sale_status ENUM('PENDING', 'COMPLETED', 'CANCELED');

    -- o "catch global"
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
        BEGIN
            ROLLBACK;
            RESIGNAL;
        END;

    IF p_amount IS NULL OR p_amount <= 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'O valor do pagamento deve ser maior que zero.';
    END IF;

    START TRANSACTION;

    SELECT status
    INTO v_sale_status
    FROM sale
    WHERE id_sale = p_sale_id
        FOR UPDATE;

    IF v_sale_status IS NULL THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Venda não encontrada.';
    END IF;

    IF v_sale_status <> 'PENDING' THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Pagamentos só podem ser adicionados a vendas PENDENTES.';
    END IF;

    INSERT INTO payment (
        sale_id,
        payment_method,
        amount,
        status
    )
    VALUES (
        p_sale_id,
        p_payment_method,
        p_amount,
        'APPROVED'
        );

    INSERT INTO operation_log (
        user_id,
        operation,
        description,
        result
    )
    VALUES (
        p_user_id,
        'PAYMENT_REGISTER',
        CONCAT('Pagamento de ', p_amount, ' (', p_payment_method, ') registrado para a venda #', p_sale_id),
        'SUCCESS'
        );

    COMMIT;
END;


-- ==========================================================
--       FINALIZAR VENDA (Transação Comercial Completa)
--      Baixa estoque apenas de PRODUCT; ignora SERVICE
-- ==========================================================
CREATE PROCEDURE sp_finalize_sale(
    IN p_sale_id INT UNSIGNED,
    IN p_user_id INT UNSIGNED,
    IN p_payment_method ENUM('CASH', 'PIX', 'CREDIT_CARD', 'DEBIT_CARD', 'BANK_TRANSFER'),
    IN p_payment_amount DECIMAL(14,2)
)
BEGIN
    DECLARE v_sale_status ENUM('PENDING', 'COMPLETED', 'CANCELED');
    DECLARE v_total_amount DECIMAL(14,2);
    DECLARE v_already_paid DECIMAL(14,2) DEFAULT 0.00;
    DECLARE v_total_paid DECIMAL(14,2) DEFAULT 0.00;
    DECLARE v_item_count INT DEFAULT 0;

    -- variáveis do cursor de itens
    -- 'cursor' é um ponteiro que percorre linha por linha o resultado do SELECT que junta sale_item com product para aquela venda
    DECLARE v_done INT DEFAULT FALSE;
    DECLARE v_product_id INT UNSIGNED;
    DECLARE v_item_qty DECIMAL(12,3);
    DECLARE v_product_type ENUM('PRODUCT', 'SERVICE');
    DECLARE v_stock_qty DECIMAL(12,3);

    DECLARE cur_items CURSOR FOR
        SELECT
            si.product_id,
            si.quantity,
            p.type
        FROM sale_item si
                 INNER JOIN product p ON p.id_product = si.product_id
        WHERE si.sale_id = p_sale_id;

    -- - avisa o loop quando o cursor chegar ao fim da lista de itens,
    -- sem isso, o MariaDB lançaria um aviso de "sem mais dados"
    DECLARE CONTINUE HANDLER FOR NOT FOUND SET v_done = TRUE;

    -- o "catch global"
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
        BEGIN
            ROLLBACK;
            RESIGNAL;
        END;

    START TRANSACTION;

    -- 1. valida a venda
    SELECT status, total_amount
    INTO v_sale_status, v_total_amount
    FROM sale
    WHERE id_sale = p_sale_id
        FOR UPDATE;

    IF v_sale_status IS NULL THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Venda não encontrada.';
    END IF;

    IF v_sale_status <> 'PENDING' THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Apenas vendas PENDENTES podem ser finalizadas.';
    END IF;

    SELECT COUNT(*)
    INTO v_item_count
    FROM sale_item
    WHERE sale_id = p_sale_id;

    IF v_item_count = 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Não é possível finalizar uma venda sem itens.';
    END IF;

    -- 2. Soma pagamentos anteriores já aprovados + o pagamento final (se informado)
    SELECT COALESCE(SUM(amount), 0.00)
    INTO v_already_paid
    FROM payment
    WHERE sale_id = p_sale_id
      AND status = 'APPROVED';

    SET v_total_paid = v_already_paid + COALESCE(p_payment_amount, 0.00);

    IF v_total_paid < v_total_amount THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Valor total pago insuficiente para quitar a venda.';
    END IF;

    -- 3. Percorre os itens: baixa estoque APENAS se type = 'PRODUCT'
    OPEN cur_items;

    read_loop: LOOP
        FETCH cur_items INTO v_product_id, v_item_qty, v_product_type;
        IF v_done THEN
            LEAVE read_loop;
        END IF;

        IF v_product_type = 'PRODUCT' THEN
            SET v_stock_qty = NULL;

            SELECT quantity
            INTO v_stock_qty
            FROM inventory
            WHERE product_id = v_product_id
                FOR UPDATE;

            IF v_stock_qty IS NULL OR v_stock_qty < v_item_qty THEN
                SIGNAL SQLSTATE '45000'
                    SET MESSAGE_TEXT = 'Estoque insuficiente para um ou mais produtos da venda.';
            END IF;

            UPDATE inventory
            SET quantity = quantity - v_item_qty
            WHERE product_id = v_product_id;

            INSERT INTO inventory_movement (
                product_id,
                user_id,
                sale_id,
                type,
                quantity,
                reason
            )
            VALUES (
                       v_product_id,
                       p_user_id,
                       p_sale_id,
                       'EXIT',
                       v_item_qty,
                       CONCAT('Baixa automática referente à venda #', p_sale_id)
                   );
        END IF;
        -- se v_product_type = 'SERVICE', não mexe em inventory nem em inventory_movement
    END LOOP;

    CLOSE cur_items;

    -- 4. registra o pagamento final (caso tenha sido passado nesta chamada)
    IF p_payment_amount IS NOT NULL AND p_payment_amount > 0 THEN
        IF p_payment_method IS NULL THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'Método de pagamento obrigatório quando um valor for informado.';
        END IF;

        INSERT INTO payment (
            sale_id,
            payment_method,
            amount,
            status
        )
        VALUES (
            p_sale_id,
            p_payment_method,
            p_payment_amount,
            'APPROVED'
            );
    END IF;

    -- 5. conclui a venda
    UPDATE sale
    SET status = 'COMPLETED'
    WHERE id_sale = p_sale_id;

    -- 6. registra na auditoria e no log de operação
    INSERT INTO audit_log (
        user_id,
        operation,
        table_name,
        record_id,
        old_value,
        new_value
    )
    VALUES (
        p_user_id,
        'UPDATE',
        'sale',
        p_sale_id,
        JSON_OBJECT('status', 'PENDING'),
        JSON_OBJECT('status', 'COMPLETED', 'total_amount', v_total_amount, 'total_paid', v_total_paid)
        );

    INSERT INTO operation_log (
        user_id,
        operation,
        description,
        result
    )
    VALUES (
        p_user_id,
        'SALE_FINALIZE',
        CONCAT('Venda #', p_sale_id, ' finalizada. Total: ', v_total_amount, ' | Total pago: ', v_total_paid),
        'SUCCESS'
           );

    COMMIT;
END;


-- ==========================================================
--                      CANCELAR VENDA
--   Se estava COMPLETED, estorna estoque apenas de PRODUCT
-- ==========================================================
CREATE PROCEDURE sp_cancel_sale(
    IN p_sale_id INT UNSIGNED,
    IN p_user_id INT UNSIGNED,
    IN p_reason VARCHAR(255)
)
BEGIN
    DECLARE v_sale_status ENUM('PENDING', 'COMPLETED', 'CANCELED');
    DECLARE v_done INT DEFAULT FALSE;
    DECLARE v_product_id INT UNSIGNED;
    DECLARE v_item_qty DECIMAL(12,3);
    DECLARE v_product_type ENUM('PRODUCT', 'SERVICE');

    DECLARE cur_items CURSOR FOR
        SELECT
            si.product_id,
            si.quantity,
            p.type
        FROM sale_item si
            INNER JOIN product p ON p.id_product = si.product_id
        WHERE si.sale_id = p_sale_id;

    DECLARE CONTINUE HANDLER FOR NOT FOUND SET v_done = TRUE;

    -- o "catch global"
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
        BEGIN
            ROLLBACK;
            RESIGNAL;
        END;

    START TRANSACTION;

    SELECT status
    INTO v_sale_status
    FROM sale
    WHERE id_sale = p_sale_id
        FOR UPDATE;

    IF v_sale_status IS NULL THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Venda não encontrada.';
    END IF;

    IF v_sale_status = 'CANCELED' THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Esta venda já está cancelada.';
    END IF;

    -- se a venda ja havia sido concluida, devolve apenas os PRODUCT ao estoque
    IF v_sale_status = 'COMPLETED' THEN
        OPEN cur_items;

        read_loop: LOOP
            FETCH cur_items INTO v_product_id, v_item_qty, v_product_type;
            IF v_done THEN
                LEAVE read_loop;
            END IF;

            IF v_product_type = 'PRODUCT' THEN
                UPDATE inventory
                SET quantity = quantity + v_item_qty
                WHERE product_id = v_product_id;

                INSERT INTO inventory_movement (
                    product_id,
                    user_id,
                    sale_id,
                    type,
                    quantity,
                    reason
                )
                VALUES (
                    v_product_id,
                    p_user_id,
                    p_sale_id,
                    'ENTRY',
                    v_item_qty,
                    COALESCE(p_reason, CONCAT('Estorno referente ao cancelamento da venda #', p_sale_id))
                    );
            END IF;
        END LOOP;

        CLOSE cur_items;

        UPDATE payment
        SET status = 'REFUNDED'
        WHERE sale_id = p_sale_id
          AND status = 'APPROVED';
    END IF;

    UPDATE sale
    SET status = 'CANCELED'
    WHERE id_sale = p_sale_id;

    INSERT INTO audit_log (
        user_id,
        operation,
        table_name,
        record_id,
        old_value,
        new_value
    )
    VALUES (
        p_user_id,
        'UPDATE',
        'sale',
        p_sale_id,
        JSON_OBJECT('status', v_sale_status),
        JSON_OBJECT('status', 'CANCELED', 'reason', p_reason)
        );

    INSERT INTO operation_log (
        user_id,
        operation,
        description,
        result
    )
    VALUES (
        p_user_id,
        'SALE_CANCEL',
        CONCAT('Venda #', p_sale_id, ' cancelada. Motivo: ', COALESCE(p_reason, 'Nao informado')),
        'SUCCESS'
        );

    COMMIT;
END;