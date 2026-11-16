-- Safra: coluna de versão para o bloqueio otimista (@Version em CycleJpaEntity).
--
-- Por que existe: lançar a colheita (PUT /cycles/{id}/harvest) e concluir a safra (PUT /cycles/{id}/finalize) ao
-- mesmo tempo gravavam a safra inteira a partir de leituras antigas, e a segunda gravação apagava a primeira
-- (a safra concluída voltava a ativa, ou a colheita sumia). Com a versão, quem chega depois recebe 409.
--
-- NOT NULL DEFAULT 0 é obrigatório: o Hibernate trata versão nula como entidade nova no merge, então nenhuma
-- linha existente pode ficar sem versão. O ddl-auto=update já cria a coluna assim ao subir o backend (o
-- columnDefinition da entidade traz o DEFAULT); o script documenta a mudança e permite aplicá-la antes.
--
-- Bloqueio: ADD COLUMN com DEFAULT constante não reescreve a tabela e guarda o valor no catálogo
-- (PostgreSQL 17, ALTER TABLE, "Notes": https://www.postgresql.org/docs/17/sql-altertable.html; desde o
-- PostgreSQL 11, https://www.postgresql.org/docs/17/ddl-alter.html). O lock_timeout faz o comando desistir em vez
-- de enfileirar as leituras atrás de uma transação longa; se desistir, rode de novo.
--
-- Como rodar (quando o Carlos mandar; é idempotente):
--   psql -h ... -d safralogic -v ON_ERROR_STOP=1 -f docs/sql/2026-11-cycle-version.sql
-- Não é Flyway: o projeto usa ddl-auto=update.
--
-- REVERSÃO (o código antigo ignora a coluna, então só remova se for tirar o @Version):
--   ALTER TABLE cycles DROP COLUMN IF EXISTS version;

SET lock_timeout = '3s';

ALTER TABLE cycles
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;
