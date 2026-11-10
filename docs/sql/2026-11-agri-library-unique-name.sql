-- Biblioteca agrícola: nome do item único POR CONTA, só entre os ativos, sem diferenciar maiúsculas.
--
-- Por que existe: a criação e a edição conferem "já existe item ativo com este nome nesta conta?" e só
-- depois gravam. Dois envios simultâneos (o aplicativo reenviando a fila offline junto com a web) passam os
-- dois pela conferência, e a conta fica com dois itens de mesmo nome. A conferência no código continua (dá a
-- mensagem certa no caso comum); este índice fecha a corrida.
--
-- Por que índice e não constraint: a regra vale só para os ATIVOS (item excluído vira active = false e não
-- pode prender o nome) e compara em minúsculas. UNIQUE de tabela não aceita WHERE nem expressão; índice
-- único aceita os dois (PostgreSQL 16, "11.8 Partial Indexes" e "11.7 Indexes on Expressions":
-- https://www.postgresql.org/docs/16/indexes-partial.html e .../indexes-expressional.html).
-- O Hibernate não sabe declarar esse índice, então o ddl-auto=update NÃO o cria: ele só existe se este
-- script rodar. Os testes em H2 não o têm.
--
-- A mesma regra do código: AgriculturalLibraryRepository.existsByUserIdAndNameIgnoreCase, sobre a entidade
-- com @SQLRestriction("active = true"). O nome NÃO é aparado nem na conferência nem aqui: "Ureia" e "Ureia "
-- são nomes diferentes para os dois.
--
-- Como a corrida se resolve: a segunda gravação espera a primeira transação terminar; se ela confirmar, a
-- segunda recebe unique_violation (23505) com o nome do índice, e o AgriculturalLibraryPersistenceAdapter
-- devolve o mesmo 409 AGRILIBRARY_NAME_ALREADY_EXISTS da conferência.
--
-- Ordem segura (uma transação só):
--   1. conferir se já há nome repetido entre os ativos de uma conta: se houver, para com erro e nada muda;
--   2. criar o índice.
-- O passo 1 não escolhe sozinho qual item renomear ou excluir. A consulta do fim do arquivo lista os casos.
--
-- Bloqueio: CREATE UNIQUE INDEX (sem CONCURRENTLY) segura as GRAVAÇÕES em `agricultural_library` enquanto
-- constrói, e deixa as leituras passarem. Tabela pequena (dezenas de itens por conta): milissegundos.
--
-- Se o script NÃO rodar: nada quebra. Fica valendo só a conferência do serviço.
--
-- Como rodar (quando o Carlos mandar; é idempotente):
--   psql -h ... -d safralogic -v ON_ERROR_STOP=1 -f docs/sql/2026-11-agri-library-unique-name.sql
-- Não é Flyway: o projeto usa ddl-auto=update.
--
-- REVERSÃO (não perde dado):
--   DROP INDEX IF EXISTS uk_agri_library_user_name_active;

BEGIN;

SET LOCAL lock_timeout = '5s';

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM agricultural_library WHERE active
               GROUP BY user_id, lower(name) HAVING count(*) > 1) THEN
        RAISE EXCEPTION 'agricultural_library tem nome repetido entre os ativos de uma conta: resolva antes de criar uk_agri_library_user_name_active (consulta no fim deste arquivo)';
    END IF;
END $$;

CREATE UNIQUE INDEX IF NOT EXISTS uk_agri_library_user_name_active
    ON agricultural_library (user_id, lower(name))
    WHERE active;

COMMIT;

-- Conferência (rodar à mão se o passo 1 parar com erro): os nomes repetidos por conta.
--   SELECT user_id, lower(name) AS nome, count(*) AS itens, array_agg(id ORDER BY id) AS ids
--     FROM agricultural_library WHERE active GROUP BY user_id, lower(name) HAVING count(*) > 1;
