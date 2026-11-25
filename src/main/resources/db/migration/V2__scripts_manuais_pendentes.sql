-- O que os scripts manuais faziam e nem todo banco tem, agora em migração (Fase 1 do Flyway): quatro scripts de
-- docs/sql e três CHECK antigos de enum.
--
-- Por que existe: a V1 é o que todo banco existente tem em comum. O banco local estava sem estes objetos,
-- e o código já depende deles: o CyclePersistenceAdapter e o AgriculturalLibraryPersistenceAdapter traduzem
-- a recusa do banco pelo nome do índice, e o feed de sincronização dos relatórios usa idx_sync_feed_reports_v2.
-- Idempotente: onde o script manual já rodou (IF NOT EXISTS / IF EXISTS), nada muda; onde não rodou, aplica.
--
-- Origem, sem mudança de regra:
--   docs/sql/2026-11-agri-library-unique-name.sql
--   docs/sql/2026-11-cycle-one-active-per-field.sql
--   docs/sql/2026-11-producer-unique-among-active.sql
--   docs/sql/2026-11-report-status.sql (bloco 2)
--   memória do projeto "hibernate-check-de-enum": os CHECK antigos de enum que o ddl-auto=update criou e que
--   recusam valor novo no insert (derrubados à mão só no banco de desenvolvimento)
--
-- Uma transação só (padrão do Flyway). Se houver repetição, a migração para com erro, nada muda e o backend
-- não sobe: resolver a repetição (consultas no fim de cada script de docs/sql) e subir de novo.
-- Índices sem CONCURRENTLY, de propósito: CONCURRENTLY não roda em transação, e aqui a checagem, os índices e a
-- troca da constraint do produtor precisam ser atômicos. As quatro tabelas são pequenas (medido no banco local
-- em 25/11/2026: de 3 a 11 linhas, até 128 kB), e a nota schema-migrations reserva CONCURRENTLY para tabela
-- grande. A trava de escrita dura milissegundos; o lock_timeout abaixo impede ficar preso atrás de outra
-- transação (vale também se o Flyway rodar sem o usuário do bootstrap).

SET LOCAL lock_timeout = '5s';

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM agricultural_library WHERE active GROUP BY user_id, lower(name) HAVING count(*) > 1) THEN
        RAISE EXCEPTION 'agricultural_library tem nome repetido entre os ativos de uma conta: resolva antes (docs/sql/2026-11-agri-library-unique-name.sql)';
    END IF;
    IF EXISTS (SELECT 1 FROM cycles WHERE status = 'ACTIVE' GROUP BY field_id HAVING count(*) > 1) THEN
        RAISE EXCEPTION 'cycles tem talhão com mais de uma safra ativa: resolva antes (docs/sql/2026-11-cycle-one-active-per-field.sql)';
    END IF;
    IF EXISTS (SELECT 1 FROM producers WHERE active GROUP BY user_id, document HAVING count(*) > 1) THEN
        RAISE EXCEPTION 'producers tem (user_id, document) repetido entre os ativos: resolva antes (docs/sql/2026-11-producer-unique-among-active.sql)';
    END IF;
    IF EXISTS (SELECT 1 FROM producers WHERE active GROUP BY user_id, email HAVING count(*) > 1) THEN
        RAISE EXCEPTION 'producers tem (user_id, email) repetido entre os ativos: resolva antes (docs/sql/2026-11-producer-unique-among-active.sql)';
    END IF;
END $$;

-- Nome do item da biblioteca: único por conta, entre os ativos, sem diferenciar maiúsculas.
CREATE UNIQUE INDEX IF NOT EXISTS uk_agri_library_user_name_active
    ON agricultural_library (user_id, lower(name))
    WHERE active;

-- No máximo uma safra ativa por talhão.
CREATE UNIQUE INDEX IF NOT EXISTS uk_cycles_one_active_per_field
    ON cycles (field_id)
    WHERE status = 'ACTIVE';

-- CPF/CNPJ e e-mail do produtor: únicos por conta, só entre os ativos. O índice novo entra antes de a
-- constraint antiga sair, então não há janela sem proteção.
CREATE UNIQUE INDEX IF NOT EXISTS uk_producers_user_document_active
    ON producers (user_id, document)
    WHERE active;
CREATE UNIQUE INDEX IF NOT EXISTS uk_producers_user_email_active
    ON producers (user_id, email)
    WHERE active;
ALTER TABLE producers DROP CONSTRAINT IF EXISTS uk_producers_user_document;
ALTER TABLE producers DROP CONSTRAINT IF EXISTS uk_producers_user_email;

-- Feed de sincronização dos relatórios: o índice com a data de atualização substitui o antigo.
CREATE INDEX IF NOT EXISTS idx_sync_feed_reports_v2
    ON reports (generated_by, (COALESCE(updated_at, created_at, TIMESTAMP '1970-01-01 00:00:00')), id);
DROP INDEX IF EXISTS idx_sync_feed_reports;

-- CHECK antigos de enum, de quando o Hibernate os gerava: as colunas hoje usam conversor, e a constraint recusaria
-- os valores novos (LIMING_SMP_INDEX e CATION_BALANCE no cálculo, OUT_OF_RANGE na camada do laudo, o alerta do
-- ZARC). Em banco onde já saíram, IF EXISTS não faz nada.
ALTER TABLE soil_calculations DROP CONSTRAINT IF EXISTS soil_calculations_method_check;
ALTER TABLE soil_analysis_layers DROP CONSTRAINT IF EXISTS soil_analysis_layers_consistency_status_check;
ALTER TABLE alerts DROP CONSTRAINT IF EXISTS alerts_type_check;
