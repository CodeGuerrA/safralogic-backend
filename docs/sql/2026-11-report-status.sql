-- Relatório em segundo plano (RNF07): situação do pedido e índice do feed acompanhando a nova expressão.
--
-- 1) Colunas. O ddl-auto=update cria as três sozinho no início do backend; este bloco existe para o banco que
--    for preparado antes do deploy. ADD COLUMN com DEFAULT constante não reescreve a tabela desde o
--    PostgreSQL 11 (docs 16, ALTER TABLE, Notes): as linhas antigas leem 'READY' do catálogo. O ALTER ainda
--    pede ACCESS EXCLUSIVE por um instante; o lock_timeout faz ele desistir em vez de enfileirar as leituras
--    atrás de uma transação longa. Se desistir, rode de novo.
--    Sem CHECK de propósito: status e failure_code são texto validado pelo enum do domínio (memória
--    hibernate-check-de-enum: CHECK gerada nunca é recriada e quebra o insert de valor novo).
--
-- 2) Índice do feed. O relatório passou de CREATED_ONLY para COALESCE(updated_at, created_at, ...) em
--    SyncFeedSource; o Postgres só usa o índice se a expressão for IDÊNTICA à da consulta. Cria o novo com
--    outro nome e só depois derruba o antigo, para nunca ficar sem índice. 2026-11-sync-feed-indexes.sql já
--    está aplicado e não se edita: rodá-lo de novo recriaria o índice antigo (inofensivo, só ocupa espaço;
--    derrube com o DROP do fim).
--
-- Como rodar, quando o Carlos mandar: o bloco 1 numa sessão normal, antes ou junto do deploy; o bloco 2 DEPOIS
-- que o backend novo estiver no ar (expandir, depois contrair: o código antigo ainda lê pela expressão antiga),
-- um comando por vez, FORA de transação (CONCURRENTLY não roda dentro de uma), sem a opção
-- -1/--single-transaction do psql. Não há Flyway neste projeto: o script é aplicado à mão.
-- Reversão: bloco 2 ao contrário (recriar idx_sync_feed_reports com COALESCE(created_at, ...) e derrubar o
-- _v2); bloco 1, ALTER TABLE reports DROP COLUMN status, DROP COLUMN failure_code, DROP COLUMN updated_at
-- (só depois de voltar o código, que exige as colunas).

-- Bloco 1
SET lock_timeout = '5s';
ALTER TABLE reports
    ADD COLUMN IF NOT EXISTS status varchar(16) NOT NULL DEFAULT 'READY',
    ADD COLUMN IF NOT EXISTS failure_code varchar(32),
    ADD COLUMN IF NOT EXISTS updated_at timestamp(6);
RESET lock_timeout;

-- Bloco 2
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_sync_feed_reports_v2 ON reports (generated_by, (COALESCE(updated_at, created_at, TIMESTAMP '1970-01-01 00:00:00')), id);
DROP INDEX CONCURRENTLY IF EXISTS idx_sync_feed_reports;
