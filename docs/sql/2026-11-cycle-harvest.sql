-- Safra: colheita lançada (sacas do romaneio, área colhida e preço da saca), para o resultado da safra.
--
-- Por que existe: com o custo das operações e a colheita, a safra mostra produtividade, custo por saca,
-- receita bruta, lucro operacional e lucratividade (Embrapa Soja, Circular Técnica 102, fórmulas 1, 3 e 5).
-- As sacas vêm do romaneio, já com o desconto de umidade do comprador; a área colhida é guardada na colheita
-- para o resultado não mudar se a área do talhão for editada depois.
--
-- O ddl-auto=update já cria estas colunas ao subir o backend. O script documenta a mudança e permite
-- aplicá-la antes, com o tempo de espera de bloqueio limitado.
--
-- Tipos: NUMERIC exato (PostgreSQL 17, "8.1.2 Arbitrary Precision Numbers":
-- https://www.postgresql.org/docs/17/datatype-numeric.html). A área usa a escala de fields.area (12,4).
--
-- Bloqueio: ADD COLUMN anulável e sem DEFAULT não reescreve a tabela; as safras existentes ficam com NULL,
-- que quer dizer "colheita não lançada" (PostgreSQL 17, ALTER TABLE, "Notes":
-- https://www.postgresql.org/docs/17/sql-altertable.html). O lock_timeout faz o comando desistir em vez de
-- enfileirar as leituras atrás de uma transação longa; se desistir, rode de novo.
--
-- Sem CHECK: "não negativo" fica no pedido (DTO) e "área colhida até a área do talhão" na entidade Cycle,
-- porque depende de outra tabela.
--
-- Como rodar (quando o Carlos mandar; é idempotente):
--   psql -h ... -d safralogic -v ON_ERROR_STOP=1 -f docs/sql/2026-11-cycle-harvest.sql
-- Não é Flyway: o projeto usa ddl-auto=update.
--
-- REVERSÃO (perde as colheitas lançadas):
--   ALTER TABLE cycles DROP COLUMN IF EXISTS harvested_bags,
--                      DROP COLUMN IF EXISTS harvested_area_hectares,
--                      DROP COLUMN IF EXISTS sale_price_per_bag;

SET lock_timeout = '3s';

ALTER TABLE cycles
    ADD COLUMN IF NOT EXISTS harvested_bags NUMERIC(12, 2),
    ADD COLUMN IF NOT EXISTS harvested_area_hectares NUMERIC(12, 4),
    ADD COLUMN IF NOT EXISTS sale_price_per_bag NUMERIC(10, 2);
