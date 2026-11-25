-- Fase 3a: cada tabela passa para o schema do seu módulo (um dono por tabela, medido nas entidades em 25/11/2026).
--
-- SET SCHEMA só troca metadado: não reescreve a tabela, e leva junto os índices, as restrições e as sequências de
-- identity (PostgreSQL 16, ALTER TABLE, "SET SCHEMA"). Os grants da tabela vão com ela. A trava é curta, mas é
-- ACCESS EXCLUSIVE: o lock_timeout faz a migração falhar em vez de enfileirar as requisições atrás dela.
-- O histórico do Flyway continua em public. O módulo "user" usa o schema "account" ("user" é palavra reservada).
-- Idempotente: tabela que já está no schema do módulo é pulada.
SET LOCAL lock_timeout = '5s';

DO $$
DECLARE
    move record;
BEGIN
    FOR move IN
        SELECT * FROM (VALUES
            ('agricultural_library', 'agrilibrary'),
            ('soil_calculations', 'agrocalculator'),
            ('alerts', 'alert'),
            ('cycles', 'cycle'),
            ('farms', 'farm'),
            ('fields', 'field'),
            ('inventory_items', 'inventory'),
            ('operation_inputs', 'inventory'),
            ('stock_movements', 'inventory'),
            ('operations', 'operation'),
            ('producers', 'producer'),
            ('reports', 'reports'),
            ('soil_analyses', 'soilanalysis'),
            ('soil_analysis_layers', 'soilanalysis'),
            ('sync_tombstones', 'sync'),
            ('users', 'account'),
            ('user_remote_wipe_requests', 'account'),
            ('visits', 'visit'),
            ('visit_diagnostic_item', 'visit'),
            ('zarc_cycle_plans', 'zarc'),
            ('zarc_field_profiles', 'zarc'),
            ('zarc_planting_windows', 'zarc'),
            ('zarc_source_versions', 'zarc')
        ) AS t(table_name, module_schema)
    LOOP
        -- O bootstrap cria os schemas com o migrator como dono. Sem bootstrap (Flyway como superusuário), cria aqui.
        IF NOT EXISTS (SELECT 1 FROM pg_namespace WHERE nspname = move.module_schema) THEN
            EXECUTE format('CREATE SCHEMA %I', move.module_schema);
        END IF;
        IF to_regclass(format('public.%I', move.table_name)) IS NOT NULL THEN
            EXECUTE format('ALTER TABLE public.%I SET SCHEMA %I', move.table_name, move.module_schema);
        END IF;
    END LOOP;
END
$$;
