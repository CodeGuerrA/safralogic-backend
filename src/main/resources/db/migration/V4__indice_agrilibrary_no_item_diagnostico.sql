-- Índice da coluna que deixou de ser chave estrangeira na V3: visit_diagnostic_item.agrilibrary_id (referência por id
-- ao item da biblioteca, outro módulo). Sem ele, "em quais diagnósticos este item aparece" varreria a tabela inteira.
--
-- CONCURRENTLY: não trava a escrita enquanto o índice é construído (forma segura do pg-aiguide / PostgreSQL 16,
-- CREATE INDEX). Por isso esta migração roda fora de transação (V4__...sql.conf: executeInTransaction=false), e é
-- por isso que ela é separada da V3, que roda em transação.
-- Idempotente (IF NOT EXISTS). Se uma execução for interrompida, o PostgreSQL deixa um índice INVÁLIDO com este
-- nome: DROP INDEX CONCURRENTLY idx_visit_diagnostic_item_agrilibrary_id e subir de novo.

-- Sem transação, o SET vale para a sessão do Flyway nesta migração.
SET lock_timeout = '5s';

CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_visit_diagnostic_item_agrilibrary_id
    ON public.visit_diagnostic_item USING btree (agrilibrary_id);
