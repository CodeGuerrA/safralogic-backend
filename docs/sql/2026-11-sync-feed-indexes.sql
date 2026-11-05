-- Índices do feed de sincronização (GET /api/v1/sync/changes/{entity}).
--
-- A consulta pagina por (COALESCE(updated_at, created_at, '1970-01-01'), id) com comparação de linha
-- `(expr, id) > (:ts, :id)`, dentro de um dono. O Postgres só casa o índice se a expressão da consulta for
-- IDÊNTICA à do índice: se mudar uma, mude a outra (SyncFeedSource). O JPA (@Index) não declara expressão,
-- por isso estes ficam aqui e não nas entidades. As lápides (sync_tombstones) já têm índice pela entidade.
--
-- Por que composto e não só a expressão: medido em Postgres 16.11 com 60 mil operações, um dono com metade
-- delas e cursor recente (SyncFeedPostgresTest): só (expr, id) NÃO é usado pela consulta com junção (o
-- planejador prefere o índice de field_id e filtra: 3,3 ms, 5.760 linhas descartadas por talhão); com a coluna
-- que liga ao dono na frente, (field_id, expr, id), o Index Cond cobre dono E cursor (0,37 ms, nenhuma linha
-- descartada). Por isso a coluna de junção vem primeiro em cada índice.
--
-- Como rodar: um comando por vez, FORA de transação (CONCURRENTLY não roda dentro de uma), quando o Carlos mandar.
--   psql -h ... -d ... -f docs/sql/2026-11-sync-feed-indexes.sql      (sem a opção -1/--single-transaction)
-- É idempotente (IF NOT EXISTS). Não é Flyway: o projeto usa ddl-auto=update, que não cria estes.
-- Reversão: DROP INDEX CONCURRENTLY IF EXISTS <nome>; (não altera dado).

-- Dono na própria linha
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_sync_feed_agricultural_library ON agricultural_library (user_id, (COALESCE(updated_at, created_at, TIMESTAMP '1970-01-01 00:00:00')), id);
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_sync_feed_producers ON producers (user_id, (COALESCE(updated_at, created_at, TIMESTAMP '1970-01-01 00:00:00')), id);
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_sync_feed_farms ON farms (user_id, (COALESCE(updated_at, created_at, TIMESTAMP '1970-01-01 00:00:00')), id);
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_sync_feed_reports ON reports (generated_by, (COALESCE(created_at, TIMESTAMP '1970-01-01 00:00:00')), id);
-- Dono pela junção
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_sync_feed_fields ON fields (farm_id, (COALESCE(updated_at, created_at, TIMESTAMP '1970-01-01 00:00:00')), id);
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_sync_feed_cycles ON cycles (field_id, (COALESCE(updated_at, created_at, TIMESTAMP '1970-01-01 00:00:00')), id);
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_sync_feed_operations ON operations (field_id, (COALESCE(updated_at, created_at, TIMESTAMP '1970-01-01 00:00:00')), id);
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_sync_feed_visits ON visits (field_id, (COALESCE(updated_at, created_at, TIMESTAMP '1970-01-01 00:00:00')), id);
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_sync_feed_soil_analyses ON soil_analyses (field_id, (COALESCE(updated_at, created_at, TIMESTAMP '1970-01-01 00:00:00')), id);
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_sync_feed_soil_analysis_layers ON soil_analysis_layers (soil_analysis_id, (COALESCE(updated_at, created_at, TIMESTAMP '1970-01-01 00:00:00')), id);
-- Imutável: sem updated_at
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_sync_feed_soil_calculations ON soil_calculations (field_id, (COALESCE(created_at, TIMESTAMP '1970-01-01 00:00:00')), id);
