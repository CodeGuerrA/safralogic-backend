-- Estoque de insumos: insumo por fazenda, extrato de lançamentos e insumos usados por operação.
--
-- Por que existe: o técnico cadastra os insumos (sementes, fertilizantes, corretivos, defensivos) e o estoque
-- baixa sozinho ao finalizar a operação que os usou; o custo de insumo da safra vem dessa baixa.
--
-- O ddl-auto=update já cria estas tabelas ao subir o backend. O script documenta e permite aplicar antes.
-- Só tabelas novas: nada de ALTER em tabela existente, então não há reescrita nem bloqueio de tabela em uso.
--
-- Tipos: NUMERIC exato (PostgreSQL 17, 8.1.2 "Arbitrary Precision Numbers"), 3 casas na quantidade,
-- 4 no custo unitário (o custo médio vira dízima) e 2 nos valores em R$.
--
-- CHECK balance >= 0: segunda defesa do saldo; a primeira é a regra do domínio sob o lock da linha
-- (SELECT ... FOR UPDATE, PostgreSQL 17, "13.3 Explicit Locking": row-level locks).
-- UNIQUE em reverses_movement_id: cada saída é estornada no máximo uma vez (nulos não colidem).
--
-- Como rodar (quando o Carlos mandar; é idempotente):
--   psql -h ... -d safralogic -v ON_ERROR_STOP=1 -f docs/sql/2026-11-inventory.sql
-- Não é Flyway: o projeto usa ddl-auto=update.
--
-- REVERSÃO (perde o estoque lançado):
--   DROP TABLE IF EXISTS operation_inputs; DROP TABLE IF EXISTS stock_movements; DROP TABLE IF EXISTS inventory_items;

SET lock_timeout = '3s';

CREATE TABLE IF NOT EXISTS inventory_items (
    id              BIGSERIAL PRIMARY KEY,
    farm_id         BIGINT        NOT NULL,
    user_id         VARCHAR(255)  NOT NULL,
    name            VARCHAR(120)  NOT NULL,
    category        VARCHAR(30)   NOT NULL,
    unit            VARCHAR(10)   NOT NULL,
    minimum_balance NUMERIC(14, 3),
    balance         NUMERIC(14, 3) NOT NULL,
    average_cost    NUMERIC(14, 4) NOT NULL,
    active          BOOLEAN       NOT NULL DEFAULT TRUE,
    deactivated_at  TIMESTAMP,
    created_at      TIMESTAMP,
    updated_at      TIMESTAMP,
    CONSTRAINT ck_inventory_items_balance_not_negative CHECK (balance >= 0)
);
CREATE INDEX IF NOT EXISTS idx_inventory_items_user_farm ON inventory_items (user_id, farm_id, active);

CREATE TABLE IF NOT EXISTS stock_movements (
    id                   BIGSERIAL PRIMARY KEY,
    item_id              BIGINT         NOT NULL,
    type                 VARCHAR(20)    NOT NULL,
    quantity             NUMERIC(14, 3) NOT NULL,
    unit_cost            NUMERIC(14, 4) NOT NULL,
    total_cost           NUMERIC(14, 2) NOT NULL,
    occurred_on          DATE           NOT NULL,
    operation_id         BIGINT,
    cycle_id             BIGINT,
    reverses_movement_id BIGINT,
    note                 VARCHAR(255),
    created_by           VARCHAR(255),
    created_at           TIMESTAMP,
    CONSTRAINT uk_stock_movements_reverses UNIQUE (reverses_movement_id)
);
CREATE INDEX IF NOT EXISTS idx_stock_movements_item_date ON stock_movements (item_id, occurred_on, id);
CREATE INDEX IF NOT EXISTS idx_stock_movements_cycle ON stock_movements (cycle_id, type);

CREATE TABLE IF NOT EXISTS operation_inputs (
    id                 BIGSERIAL PRIMARY KEY,
    operation_id       BIGINT         NOT NULL,
    item_id            BIGINT         NOT NULL,
    quantity           NUMERIC(14, 3) NOT NULL,
    output_movement_id BIGINT,
    CONSTRAINT uk_operation_inputs_operation_item UNIQUE (operation_id, item_id)
);
CREATE INDEX IF NOT EXISTS idx_operation_inputs_item ON operation_inputs (item_id);
