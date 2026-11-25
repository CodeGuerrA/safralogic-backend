-- Bootstrap do banco do SafraLogic: usuários separados e defesa em profundidade (Fase 1 do Flyway).
--
-- Roda como superusuário (bootstrap.sh), com psql 15 ou mais novo. As senhas vêm das variáveis de ambiente
-- DB_MIGRATOR_PASSWORD e DB_APP_PASSWORD, lidas por \getenv: nunca ficam em arquivo nem nos argumentos.
--   safralogic_migrator  dono da estrutura; é o usuário do Flyway (spring.flyway.user).
--   safralogic_app       o da aplicação (spring.datasource.username): só lê e grava dados, sem DDL.
-- Assim, SQL injection na aplicação não apaga tabela, e a senha do Flyway vazada não cria usuário.
--
-- Idempotente: pode rodar de novo a qualquer momento (troca as senhas e reaplica os grants). Rode de novo também
-- se alguma migração tiver rodado com outro usuário (FLYWAY_USER vazio cai no do datasource): a tabela criada por
-- ele não recebe o grant padrão do migrator, e a aplicação daria "permission denied" nela.
-- Fonte: ~/ClaudeBrain/principios/database-isolation.md, itens 1 e 2 da receita; referência emater-api.
-- Fase 3a: um schema por módulo, com um usuário de aplicação só; usuário e pool por módulo são a Fase 3b.

\set ON_ERROR_STOP on
-- O ALTER ROLE ... PASSWORD abaixo iria em texto claro para o log do servidor com log_statement = ddl ou all.
-- Só nesta sessão (precisa de superusuário, que é quem roda o bootstrap).
SET log_statement = 'none';
\getenv migrator_password DB_MIGRATOR_PASSWORD
\getenv app_password DB_APP_PASSWORD
\if :{?migrator_password}
\else
\echo 'Defina DB_MIGRATOR_PASSWORD no ambiente.'
\quit 1
\endif
\if :{?app_password}
\else
\echo 'Defina DB_APP_PASSWORD no ambiente.'
\quit 1
\endif

-- 1. Os usuários, sem superusuário, sem criar banco e sem criar usuário.
SELECT 'CREATE ROLE safralogic_migrator LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE'
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'safralogic_migrator') \gexec
SELECT 'CREATE ROLE safralogic_app LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE'
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'safralogic_app') \gexec

SELECT format('ALTER ROLE safralogic_migrator WITH PASSWORD %L', :'migrator_password') \gexec
SELECT format('ALTER ROLE safralogic_app WITH PASSWORD %L', :'app_password') \gexec

-- 2. O banco: ninguém conecta nem cria objeto temporário sem ser chamado.
SELECT format('REVOKE ALL ON DATABASE %I FROM PUBLIC', current_database()) \gexec
SELECT format('GRANT CONNECT ON DATABASE %I TO safralogic_migrator, safralogic_app', current_database()) \gexec

-- 3. O schema public: só o migrator cria objeto nele (no Postgres 15+ o PUBLIC já não cria; aqui fica explícito
--    para o banco que veio de versão antiga).
REVOKE CREATE ON SCHEMA public FROM PUBLIC;
GRANT USAGE, CREATE ON SCHEMA public TO safralogic_migrator;
GRANT USAGE ON SCHEMA public TO safralogic_app;

-- 3b. Um schema por módulo (Fase 3a), com o migrator como dono e a aplicação só com USAGE. O PUBLIC não cria
--     nada neles: o dono de um schema novo é o único com CREATE. O módulo "user" usa o schema "account", porque
--     "user" é palavra reservada no PostgreSQL. AO CRIAR UM MÓDULO COM TABELA: incluir o schema nesta lista, no
--     search_path do passo 6 e na migração que move as tabelas.
DO $$
DECLARE
    module_schema text;
BEGIN
    FOREACH module_schema IN ARRAY ARRAY['agrilibrary', 'agrocalculator', 'alert', 'cycle', 'farm', 'field',
            'inventory', 'operation', 'producer', 'reports', 'soilanalysis', 'sync', 'account', 'visit', 'zarc']
    LOOP
        EXECUTE format('CREATE SCHEMA IF NOT EXISTS %I AUTHORIZATION safralogic_migrator', module_schema);
        -- Schema criado antes do bootstrap (Flyway como superusuário) fica com outro dono; sem isto o migrator
        -- recebe "permission denied for schema" na próxima migração.
        EXECUTE format('ALTER SCHEMA %I OWNER TO safralogic_migrator', module_schema);
        EXECUTE format('GRANT USAGE ON SCHEMA %I TO safralogic_app', module_schema);
        EXECUTE format('GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA %I TO safralogic_app',
                module_schema);
        EXECUTE format('GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA %I TO safralogic_app', module_schema);
        EXECUTE format('ALTER DEFAULT PRIVILEGES FOR ROLE safralogic_migrator IN SCHEMA %I '
                'GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO safralogic_app', module_schema);
        EXECUTE format('ALTER DEFAULT PRIVILEGES FOR ROLE safralogic_migrator IN SCHEMA %I '
                'GRANT USAGE, SELECT ON SEQUENCES TO safralogic_app', module_schema);
    END LOOP;
END
$$;

-- 4. O que já existe passa a ser do migrator. As sequências de identity acompanham a tabela.
DO $$
DECLARE
    item record;
BEGIN
    FOR item IN
        SELECT format('ALTER TABLE %I.%I OWNER TO safralogic_migrator', schemaname, tablename) AS command
        FROM pg_tables
        WHERE schemaname IN ('public', 'agrilibrary', 'agrocalculator', 'alert', 'cycle', 'farm', 'field', 'inventory',
                'operation', 'producer', 'reports', 'soilanalysis', 'sync', 'account', 'visit', 'zarc')
          AND tableowner <> 'safralogic_migrator'
    LOOP
        EXECUTE item.command;
    END LOOP;
END
$$;

-- 5. A aplicação: dados das tabelas que já existem e das que o migrator criar daqui em diante.
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO safralogic_app;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO safralogic_app;
ALTER DEFAULT PRIVILEGES FOR ROLE safralogic_migrator IN SCHEMA public
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO safralogic_app;
ALTER DEFAULT PRIVILEGES FOR ROLE safralogic_migrator IN SCHEMA public
    GRANT USAGE, SELECT ON SEQUENCES TO safralogic_app;
-- Menos o histórico do Flyway, que a aplicação não usa (o callback db/migration/afterMigrate.sql repete isto a cada
-- migrate, para o banco em que a tabela nasce depois do bootstrap).
SELECT 'REVOKE ALL ON public.flyway_schema_history FROM safralogic_app'
WHERE to_regclass('public.flyway_schema_history') IS NOT NULL \gexec

-- 6. Defesa em profundidade por usuário: search_path fixo (CVE-2018-1058) e tempos-limite.
--    30 s por instrução: a maior medida, o DELETE de uma safra do ZARC (542.105 linhas), levou 455 ms.
--    Sem idle_session_timeout: ele derrubaria as conexões paradas do pool.
ALTER ROLE safralogic_app SET search_path = public, agrilibrary, agrocalculator, alert, cycle, farm, field, inventory,
    operation, producer, reports, soilanalysis, sync, account, visit, zarc;
ALTER ROLE safralogic_app SET statement_timeout = '30s';
ALTER ROLE safralogic_app SET idle_in_transaction_session_timeout = '60s';
ALTER ROLE safralogic_app SET lock_timeout = '10s';
-- O migrator não tem limite por instrução (índice grande pode demorar), mas não espera trava para sempre.
ALTER ROLE safralogic_migrator SET search_path = public, agrilibrary, agrocalculator, alert, cycle, farm, field,
    inventory, operation, producer, reports, soilanalysis, sync, account, visit, zarc;
ALTER ROLE safralogic_migrator SET lock_timeout = '10s';
