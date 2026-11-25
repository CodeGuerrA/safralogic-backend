-- Reversão das migrações V3 a V5 (Fase 2 e Fase 3a do isolamento do banco), para voltar à versão da aplicação
-- anterior a elas (histórico do Flyway em V2). Só para emergência depois de um deploy: nada aqui apaga dado.
--
-- Como rodar: com o safralogic_migrator (dono das tabelas e do histórico), DEPOIS de parar a aplicação nova e
-- ANTES de subir a antiga, fora de transação (cada comando confirma sozinho; o DROP INDEX CONCURRENTLY exige):
--   psql -v ON_ERROR_STOP=1 -U safralogic_migrator -d safralogic -f db/rollback/reverter-v3-a-v5.sql
-- Repetível: cada passo confere o estado antes de agir. Os schemas dos módulos ficam (vazios); a role da aplicação
-- já tem public no começo do search_path.
--
-- Ensaiado em 25/11/2026 num PostgreSQL 16 descartável: V1 a V5 e esta reversão dão o mesmo
-- pg_dump --schema-only de V1 e V2 sozinhas.

SET lock_timeout = '5s';

-- 1. Desfaz a V5: cada tabela volta ao public (só metadado; índices, restrições e sequências vão junto).
DO $$
DECLARE
    move record;
BEGIN
    FOR move IN
        SELECT c.relname AS table_name, n.nspname AS module_schema
        FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
        WHERE c.relkind IN ('r', 'p')
          AND n.nspname IN ('agrilibrary', 'agrocalculator', 'alert', 'cycle', 'farm', 'field', 'inventory',
                'operation', 'producer', 'reports', 'soilanalysis', 'sync', 'account', 'visit', 'zarc')
    LOOP
        EXECUTE format('ALTER TABLE %I.%I SET SCHEMA public', move.module_schema, move.table_name);
    END LOOP;
END
$$;

-- 2. Desfaz a V4 (o índice não atrapalha a versão antiga, mas a reversão deixa o schema como era).
DROP INDEX CONCURRENTLY IF EXISTS public.idx_visit_diagnostic_item_agrilibrary_id;

-- 3. Desfaz a V3. Sem as chaves estrangeiras, a aplicação nova pode ter gravado referência a linha inexistente;
--    se houver, para aqui e mostra quantas, para decidir o que fazer com elas antes de recriar as FKs.
DO $$
DECLARE
    orphans bigint;
BEGIN
    SELECT (SELECT count(*) FROM public.operations o WHERE o.field_id IS NOT NULL
                AND NOT EXISTS (SELECT 1 FROM public.fields f WHERE f.id = o.field_id))
         + (SELECT count(*) FROM public.cycles c WHERE c.field_id IS NOT NULL
                AND NOT EXISTS (SELECT 1 FROM public.fields f WHERE f.id = c.field_id))
         + (SELECT count(*) FROM public.fields f WHERE f.farm_id IS NOT NULL
                AND NOT EXISTS (SELECT 1 FROM public.farms fa WHERE fa.id = f.farm_id))
         + (SELECT count(*) FROM public.farms fa WHERE fa.producer_id IS NOT NULL
                AND NOT EXISTS (SELECT 1 FROM public.producers p WHERE p.id = fa.producer_id))
         + (SELECT count(*) FROM public.visit_diagnostic_item v WHERE v.agrilibrary_id IS NOT NULL
                AND NOT EXISTS (SELECT 1 FROM public.agricultural_library a WHERE a.id = v.agrilibrary_id))
      INTO orphans;
    IF orphans > 0 THEN
        RAISE EXCEPTION 'reversão parada: % referências sem a linha do outro lado; nada das FKs foi recriado', orphans;
    END IF;
END
$$;

-- NOT VALID só mexe no catálogo; o VALIDATE confere as linhas sem travar a escrita (PostgreSQL 16, ALTER TABLE).
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk6sev2cyjkikelgyuk3j0x4dpl') THEN
        ALTER TABLE public.operations ADD CONSTRAINT fk6sev2cyjkikelgyuk3j0x4dpl
            FOREIGN KEY (field_id) REFERENCES public.fields(id) NOT VALID;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fkljwid3dmm7myn3lxj6445jfcn') THEN
        ALTER TABLE public.cycles ADD CONSTRAINT fkljwid3dmm7myn3lxj6445jfcn
            FOREIGN KEY (field_id) REFERENCES public.fields(id) NOT VALID;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fkomv5dbq49wptvwmnlhg4ieubh') THEN
        ALTER TABLE public.fields ADD CONSTRAINT fkomv5dbq49wptvwmnlhg4ieubh
            FOREIGN KEY (farm_id) REFERENCES public.farms(id) NOT VALID;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fkkdi4rgtd2dbguvad94b2ynhky') THEN
        ALTER TABLE public.farms ADD CONSTRAINT fkkdi4rgtd2dbguvad94b2ynhky
            FOREIGN KEY (producer_id) REFERENCES public.producers(id) NOT VALID;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_visit_diagnostic_item_agrilibrary') THEN
        ALTER TABLE public.visit_diagnostic_item ADD CONSTRAINT fk_visit_diagnostic_item_agrilibrary
            FOREIGN KEY (agrilibrary_id) REFERENCES public.agricultural_library(id) NOT VALID;
    END IF;
END
$$;

ALTER TABLE public.operations VALIDATE CONSTRAINT fk6sev2cyjkikelgyuk3j0x4dpl;
ALTER TABLE public.cycles VALIDATE CONSTRAINT fkljwid3dmm7myn3lxj6445jfcn;
ALTER TABLE public.fields VALIDATE CONSTRAINT fkomv5dbq49wptvwmnlhg4ieubh;
ALTER TABLE public.farms VALIDATE CONSTRAINT fkkdi4rgtd2dbguvad94b2ynhky;
ALTER TABLE public.visit_diagnostic_item VALIDATE CONSTRAINT fk_visit_diagnostic_item_agrilibrary;

-- 4. O histórico volta a terminar na V2: sem isto, a versão antiga recusa subir ("migração aplicada que não
--    existe no código"). A tabela só existe onde o Flyway já rodou.
DO $$
BEGIN
    IF to_regclass('public.flyway_schema_history') IS NOT NULL THEN
        DELETE FROM public.flyway_schema_history WHERE version IN ('3', '4', '5');
    END IF;
END
$$;
