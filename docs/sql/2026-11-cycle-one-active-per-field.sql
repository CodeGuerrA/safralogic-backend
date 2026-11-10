-- Safra: no máximo UMA safra ATIVA por talhão, garantido pelo banco.
--
-- Por que existe: o CreateCycleService confere "já existe safra ativa neste talhão?" e só depois grava.
-- Duas criações simultâneas (dois toques no botão, o aplicativo reenviando a fila offline junto com a web)
-- passam as duas pela conferência antes de qualquer uma gravar, e o talhão fica com duas safras ativas.
-- A conferência no código continua (dá a mensagem certa no caso comum); este índice fecha a corrida.
--
-- Por que índice e não constraint: a regra vale só para as linhas ATIVAS (um talhão tem várias safras
-- encerradas). UNIQUE de tabela não aceita WHERE; índice único parcial aceita
-- (PostgreSQL 16, "11.8 Partial Indexes", exemplo 11.3: https://www.postgresql.org/docs/16/indexes-partial.html).
-- O Hibernate não sabe declarar índice parcial (@Index não tem WHERE), então o ddl-auto=update NÃO cria este
-- índice: ele só existe se este script rodar. Os testes em H2 não o têm; a prova no Postgres de verdade é o
-- CycleOneActivePerFieldPostgresTest (roda com SYNC_PG_URL).
--
-- Como a corrida se resolve: a segunda inserção espera a primeira transação terminar; se ela confirmar, a
-- segunda recebe unique_violation (23505) com o nome do índice, e o CyclePersistenceAdapter devolve o mesmo
-- 409 CYCLE_ACTIVE_ALREADY_EXISTS da conferência. Se a primeira desfizer, a segunda grava.
--
-- Ordem segura (uma transação só):
--   1. conferir se já há talhão com mais de uma safra ativa: se houver, para com erro e nada muda;
--   2. criar o índice.
-- O passo 1 não escolhe sozinho qual safra encerrar: isso é decisão de quem conhece o talhão. A consulta do
-- fim do arquivo lista os casos.
--
-- Bloqueio: CREATE UNIQUE INDEX (sem CONCURRENTLY) segura as GRAVAÇÕES em `cycles` enquanto constrói, e deixa
-- as leituras passarem. Tabela pequena (algumas safras por talhão): milissegundos. Se crescer muito, troque por
-- CREATE UNIQUE INDEX CONCURRENTLY, fora de transação (um índice que falhar no meio fica INVALID e precisa de
-- DROP INDEX antes de repetir).
--
-- Se o script NÃO rodar: nada quebra. O código novo só traduz a violação quando ela acontece; sem o índice,
-- fica valendo só a conferência do serviço (comportamento antigo).
--
-- Como rodar (quando o Carlos mandar; é idempotente):
--   psql -h ... -d safralogic -v ON_ERROR_STOP=1 -f docs/sql/2026-11-cycle-one-active-per-field.sql
-- Não é Flyway: o projeto usa ddl-auto=update.
--
-- REVERSÃO (não perde dado):
--   DROP INDEX IF EXISTS uk_cycles_one_active_per_field;

BEGIN;

-- Não enfileira o resto do sistema atrás de uma consulta longa: se não pegar o bloqueio em 5 s, aborta
-- sem mudar nada e dá para repetir depois.
SET LOCAL lock_timeout = '5s';

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM cycles WHERE status = 'ACTIVE' GROUP BY field_id HAVING count(*) > 1) THEN
        RAISE EXCEPTION 'cycles tem talhão com mais de uma safra ativa: encerre as sobras antes de criar uk_cycles_one_active_per_field (consulta no fim deste arquivo)';
    END IF;
END $$;

CREATE UNIQUE INDEX IF NOT EXISTS uk_cycles_one_active_per_field
    ON cycles (field_id)
    WHERE status = 'ACTIVE';

COMMIT;

-- Conferência (rodar à mão se o passo 1 parar com erro): os talhões com mais de uma safra ativa.
--   SELECT field_id, count(*) AS ativas, array_agg(id ORDER BY start_date) AS safras
--     FROM cycles WHERE status = 'ACTIVE' GROUP BY field_id HAVING count(*) > 1;
