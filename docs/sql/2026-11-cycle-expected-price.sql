-- Safra: preço esperado da saca, para o ponto de equilíbrio antes da colheita.
--
-- Por que existe: o preço da saca só chegava com a colheita, e a safra em andamento ficava sem ponto de
-- equilíbrio. Com o preço esperado (digitado pelo produtor), o ponto de equilíbrio sai antes da colheita:
-- custo por hectare ÷ preço (Embrapa Soja, Circular Técnica 102; a CT 126 também usa o preço de venda esperado).
-- Quando a colheita é lançada, o preço dela passa a valer; o esperado nunca projeta receita nem lucro.
--
-- O ddl-auto=update já cria esta coluna ao subir o backend. O script documenta a mudança e permite aplicá-la
-- antes, com o tempo de espera de bloqueio limitado.
--
-- Tipo: NUMERIC(10, 2), o mesmo de sale_price_per_bag (PostgreSQL 17, "8.1.2 Arbitrary Precision Numbers":
-- https://www.postgresql.org/docs/17/datatype-numeric.html).
--
-- Bloqueio: ADD COLUMN anulável e sem DEFAULT não reescreve a tabela; as safras existentes ficam com NULL,
-- que quer dizer "preço esperado não informado" (PostgreSQL 17, ALTER TABLE, "Notes":
-- https://www.postgresql.org/docs/17/sql-altertable.html). O lock_timeout faz o comando desistir em vez de
-- enfileirar as leituras atrás de uma transação longa; se desistir, rode de novo.
--
-- Sem CHECK: "maior que zero" fica no pedido (DTO) e na entidade Cycle; um CHECK exigiria varrer a tabela.
--
-- Como rodar (quando o Carlos mandar; é idempotente):
--   psql -h ... -d safralogic -v ON_ERROR_STOP=1 -f docs/sql/2026-11-cycle-expected-price.sql
-- Não é Flyway: o projeto usa ddl-auto=update.
--
-- REVERSÃO (perde os preços esperados informados):
--   ALTER TABLE cycles DROP COLUMN IF EXISTS expected_sale_price_per_bag;

SET lock_timeout = '3s';

ALTER TABLE cycles
    ADD COLUMN IF NOT EXISTS expected_sale_price_per_bag NUMERIC(10, 2);
