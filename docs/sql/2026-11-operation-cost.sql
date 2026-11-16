-- Operação: custo total em R$ (valor da nota fiscal do serviço ou do insumo), para o custo da safra.
--
-- Por que existe: a safra passa a mostrar o custo por hectare e por saca (Embrapa Soja, Circular Técnica 102,
-- fórmula 2: CTha = COPha). O custo é somado das operações da safra, então cada operação guarda o seu.
--
-- O ddl-auto=update já cria esta coluna ao subir o backend. O script documenta a mudança e permite aplicá-la
-- antes, com o tempo de espera de bloqueio limitado.
--
-- Tipo: NUMERIC, exato, e não o tipo money, cuja saída depende do lc_monetary do servidor
-- (PostgreSQL 17, "8.1.2 Arbitrary Precision Numbers" recomenda numeric para valores monetários:
-- https://www.postgresql.org/docs/17/datatype-numeric.html; Crunchy Data, "Working with Money in Postgres":
-- https://www.crunchydata.com/blog/working-with-money-in-postgres).
--
-- Bloqueio: ADD COLUMN anulável e sem DEFAULT não reescreve a tabela; as linhas existentes ficam com NULL
-- (PostgreSQL 17, ALTER TABLE, "Notes": https://www.postgresql.org/docs/17/sql-altertable.html). O comando
-- ainda pede ACCESS EXCLUSIVE por um instante; o lock_timeout faz ele desistir em vez de enfileirar as
-- leituras atrás de uma transação longa. Se desistir, rode de novo.
--
-- NULL quer dizer "custo não informado", não zero: a safra conta à parte as operações sem custo para o
-- total não parecer completo. Sem CHECK: o "não negativo" fica no pedido (DTO), como as outras colunas.
--
-- Como rodar (quando o Carlos mandar; é idempotente):
--   psql -h ... -d safralogic -v ON_ERROR_STOP=1 -f docs/sql/2026-11-operation-cost.sql
-- Não é Flyway: o projeto usa ddl-auto=update.
--
-- REVERSÃO (perde os custos lançados):
--   ALTER TABLE operations DROP COLUMN IF EXISTS cost;

SET lock_timeout = '3s';

ALTER TABLE operations ADD COLUMN IF NOT EXISTS cost NUMERIC(12, 2);
