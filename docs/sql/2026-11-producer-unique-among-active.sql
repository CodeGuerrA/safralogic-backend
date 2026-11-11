-- Produtor: CPF/CNPJ e e-mail passam a ser únicos por conta SÓ ENTRE OS PRODUTORES ATIVOS.
--
-- Por que existe: hoje UNIQUE (user_id, document) e UNIQUE (user_id, email) valem também para o produtor
-- excluído (active = false). O agrônomo que exclui um produtor por engano e cadastra de novo com o mesmo
-- CPF recebe 409 "já cadastrado" sem nenhum produtor visível com aquele documento e sem caminho para
-- desfazer (não existe restauração de produtor). Decisão do dono do produto: o excluído libera o CPF e o
-- e-mail; a unicidade vale só entre os ativos.
--
-- Por que índice e não constraint: a regra vale só para as linhas ativas. UNIQUE de tabela não aceita WHERE;
-- índice único parcial aceita (PostgreSQL 16, "11.8 Partial Indexes":
-- https://www.postgresql.org/docs/16/indexes-partial.html). O Hibernate não sabe declarar índice parcial,
-- então o ddl-auto=update NÃO cria estes índices: eles só existem se este script rodar. Os testes em H2 não
-- os têm.
--
-- Ordem segura (uma transação só):
--   1. conferir se já há (user_id, document) ou (user_id, email) repetido ENTRE OS ATIVOS: se houver, para
--      com erro e nada muda (não pode haver, porque as constraints antigas valem para todas as linhas);
--   2. criar os dois índices parciais;
--   3. só então apagar as constraints antigas uk_producers_user_document e uk_producers_user_email.
-- Nunca fica uma janela sem proteção: o índice novo entra antes de a constraint antiga sair.
--
-- Bloqueio: CREATE UNIQUE INDEX (sem CONCURRENTLY) segura as GRAVAÇÕES em `producers` enquanto constrói e
-- deixa as leituras passarem; DROP CONSTRAINT pede ACCESS EXCLUSIVE por instantes. Tabela pequena (centenas
-- de linhas por conta): milissegundos. Se crescer muito, crie os índices com CREATE UNIQUE INDEX
-- CONCURRENTLY, fora de transação.
--
-- Se o script NÃO rodar: nada quebra. O código novo já ignora o excluído na conferência, mas o banco antigo
-- ainda recusa o CPF reaproveitado; o adaptador traduz essa recusa em 409 (comportamento de antes).
-- Se o código novo subir e o Hibernate não achar as constraints antigas no mapeamento, ele não as apaga:
-- só este script apaga.
--
-- Como rodar (quando o Carlos mandar; é idempotente):
--   psql -h ... -d safralogic -v ON_ERROR_STOP=1 -f docs/sql/2026-11-producer-unique-among-active.sql
-- Não é Flyway: o projeto usa ddl-auto=update.
--
-- REVERSÃO (só funciona se nenhum produtor excluído repete CPF/e-mail de outro da mesma conta; confira antes):
--   SELECT user_id, document, count(*) FROM producers GROUP BY user_id, document HAVING count(*) > 1;
--   SELECT user_id, email,    count(*) FROM producers GROUP BY user_id, email    HAVING count(*) > 1;
--   BEGIN;
--   ALTER TABLE producers ADD CONSTRAINT uk_producers_user_document UNIQUE (user_id, document);
--   ALTER TABLE producers ADD CONSTRAINT uk_producers_user_email UNIQUE (user_id, email);
--   DROP INDEX IF EXISTS uk_producers_user_document_active;
--   DROP INDEX IF EXISTS uk_producers_user_email_active;
--   COMMIT;
-- (e volte o código para a versão anterior, que conferia a unicidade também nos excluídos).

BEGIN;

-- Não enfileira o resto do sistema atrás de uma consulta longa: se não pegar o bloqueio em 5 s, aborta
-- sem mudar nada e dá para repetir depois.
SET LOCAL lock_timeout = '5s';

-- 1. Confere repetição entre os ativos.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM producers WHERE active GROUP BY user_id, document HAVING count(*) > 1) THEN
        RAISE EXCEPTION 'producers tem (user_id, document) repetido entre os ativos: resolva antes de criar uk_producers_user_document_active';
    END IF;
    IF EXISTS (SELECT 1 FROM producers WHERE active GROUP BY user_id, email HAVING count(*) > 1) THEN
        RAISE EXCEPTION 'producers tem (user_id, email) repetido entre os ativos: resolva antes de criar uk_producers_user_email_active';
    END IF;
END $$;

-- 2. Índices parciais novos.
CREATE UNIQUE INDEX IF NOT EXISTS uk_producers_user_document_active
    ON producers (user_id, document)
    WHERE active;

CREATE UNIQUE INDEX IF NOT EXISTS uk_producers_user_email_active
    ON producers (user_id, email)
    WHERE active;

-- 3. Só agora as constraints que valiam para as linhas excluídas também. IF EXISTS: banco já migrado ou
--    criado depois desta mudança não tem as duas.
ALTER TABLE producers DROP CONSTRAINT IF EXISTS uk_producers_user_document;
ALTER TABLE producers DROP CONSTRAINT IF EXISTS uk_producers_user_email;

COMMIT;
