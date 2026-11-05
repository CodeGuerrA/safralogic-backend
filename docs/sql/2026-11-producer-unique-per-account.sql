-- Produtor: CPF/CNPJ e e-mail passam a ser únicos POR CONTA (user_id), não no sistema inteiro.
--
-- Por que existe: a entidade ProducerJpaEntity trocou unique=true em `document` e `email` por
-- UNIQUE (user_id, document) e UNIQUE (user_id, email). Com ddl-auto=update o Hibernate CRIA a constraint
-- nova, mas NÃO apaga a antiga: sem este script, o banco continua recusando o mesmo CPF em duas carteiras.
--
-- Nomes antigos no banco local (pg_constraint, produtor.document / produtor.email isolados):
--   uk3sxmmo1tnq1blifv4i05nv18g  UNIQUE (document)
--   ukcl00u5d7wij2ph70i8l4n2k7x  UNIQUE (email)
-- Esses nomes são gerados por hash pelo Hibernate. Em outro banco podem ser outros, por isso o bloco 2
-- acha a constraint pela definição (UNIQUE de coluna única em producers) e não pelo nome.
--
-- Ordem segura (dentro de uma transação só):
--   1. conferir se há duplicado em (user_id, document) ou (user_id, email): se houver, para com erro e nada muda;
--   2. criar as constraints novas (uk_producers_user_document, uk_producers_user_email);
--   3. só então apagar as antigas.
-- A nova é MAIS FRACA que a antiga (par user_id+valor é mais permissivo que o valor sozinho): quem passava na
-- antiga passa na nova, então o passo 1 só falha com dado já corrompido. Nunca fica uma janela sem proteção:
-- a nova entra antes de a antiga sair.
--
-- Bloqueio: ADD CONSTRAINT UNIQUE e DROP CONSTRAINT pedem ACCESS EXCLUSIVE em `producers` pelo tempo da
-- construção do índice (PostgreSQL 16, ALTER TABLE). Tabela pequena (centenas de linhas por conta): milissegundos.
-- Se a tabela crescer muito, crie o índice antes com CREATE UNIQUE INDEX CONCURRENTLY e use
-- ADD CONSTRAINT ... UNIQUE USING INDEX (fora desta transação).
--
-- Se a constraint nova ainda não existir quando alguém rodar só o DROP: este script não permite, porque cria
-- antes de apagar. Se o script NÃO for rodado e o app subir com o código novo, o Hibernate cria as novas no boot
-- e as antigas continuam valendo (comportamento antigo, sem perda de dado: só segue bloqueando CPF repetido
-- entre contas).
--
-- Como rodar (quando o Carlos mandar; é idempotente):
--   psql -h ... -d safralogic -v ON_ERROR_STOP=1 -f docs/sql/2026-11-producer-unique-per-account.sql
-- Não é Flyway: o projeto usa ddl-auto=update.
--
-- REVERSÃO (só funciona se não existir o mesmo CPF/e-mail em duas contas; confira antes com as consultas abaixo):
--   SELECT document, count(*) FROM producers GROUP BY document HAVING count(*) > 1;
--   SELECT email,    count(*) FROM producers GROUP BY email    HAVING count(*) > 1;
--   BEGIN;
--   ALTER TABLE producers ADD CONSTRAINT uk3sxmmo1tnq1blifv4i05nv18g UNIQUE (document);
--   ALTER TABLE producers ADD CONSTRAINT ukcl00u5d7wij2ph70i8l4n2k7x UNIQUE (email);
--   ALTER TABLE producers DROP CONSTRAINT IF EXISTS uk_producers_user_document;
--   ALTER TABLE producers DROP CONSTRAINT IF EXISTS uk_producers_user_email;
--   COMMIT;
-- (e volte o código para a versão anterior: a versão nova consulta por dono, a anterior no sistema inteiro).

BEGIN;

-- Não enfileira o resto do sistema atrás de uma consulta longa: se não pegar o bloqueio em 5 s, aborta
-- sem mudar nada e dá para repetir depois.
SET LOCAL lock_timeout = '5s';

-- 1 e 2. Confere duplicado e cria as constraints novas.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM producers GROUP BY user_id, document HAVING count(*) > 1) THEN
        RAISE EXCEPTION 'producers tem (user_id, document) duplicado: resolva antes de criar uk_producers_user_document';
    END IF;
    IF EXISTS (SELECT 1 FROM producers GROUP BY user_id, email HAVING count(*) > 1) THEN
        RAISE EXCEPTION 'producers tem (user_id, email) duplicado: resolva antes de criar uk_producers_user_email';
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                    WHERE conrelid = 'producers'::regclass AND conname = 'uk_producers_user_document') THEN
        ALTER TABLE producers ADD CONSTRAINT uk_producers_user_document UNIQUE (user_id, document);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                    WHERE conrelid = 'producers'::regclass AND conname = 'uk_producers_user_email') THEN
        ALTER TABLE producers ADD CONSTRAINT uk_producers_user_email UNIQUE (user_id, email);
    END IF;
END $$;

-- 3. Apaga as antigas: UNIQUE de coluna única em document ou em email (qualquer que seja o nome gerado).
--    Se não existirem (script já rodado, ou banco novo criado pelo Hibernate), não faz nada.
DO $$
DECLARE
    old_constraint record;
BEGIN
    FOR old_constraint IN
        SELECT c.conname
          FROM pg_constraint c
          JOIN pg_attribute a ON a.attrelid = c.conrelid AND a.attnum = c.conkey[1]
         WHERE c.conrelid = 'producers'::regclass
           AND c.contype = 'u'
           AND array_length(c.conkey, 1) = 1
           AND a.attname IN ('document', 'email')
    LOOP
        EXECUTE format('ALTER TABLE producers DROP CONSTRAINT IF EXISTS %I', old_constraint.conname);
        RAISE NOTICE 'constraint antiga removida: %', old_constraint.conname;
    END LOOP;
END $$;

COMMIT;
