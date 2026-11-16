-- Operação: relato do que foi feito, escrito ao finalizar (completionNotes, até 2000 caracteres).
--
-- Por que existe: o relato fica no histórico da safra, inclusive depois de reabrir a operação. É obrigatório
-- para o web novo; o web antigo e o app do celular ainda finalizam sem corpo, então a coluna é anulável.
--
-- O ddl-auto=update já cria esta coluna ao subir o backend. O script documenta a mudança e permite aplicá-la
-- antes, com o tempo de espera de bloqueio limitado.
--
-- Tipo: TEXT; o limite de 2000 caracteres fica no pedido (DTO), como as outras colunas de texto livre.
--
-- Bloqueio: ADD COLUMN anulável e sem DEFAULT não reescreve a tabela; as linhas existentes ficam com NULL
-- (PostgreSQL 17, ALTER TABLE, "Notes": https://www.postgresql.org/docs/17/sql-altertable.html). O comando
-- ainda pede ACCESS EXCLUSIVE por um instante; o lock_timeout faz ele desistir em vez de enfileirar as
-- leituras atrás de uma transação longa. Se desistir, rode de novo.
--
-- NULL quer dizer "finalizada sem relato" (cliente antigo) ou "ainda não finalizada".
--
-- Como rodar (quando o Carlos mandar; é idempotente):
--   psql -h ... -d safralogic -v ON_ERROR_STOP=1 -f docs/sql/2026-11-operation-completion-notes.sql
-- Não é Flyway: o projeto usa ddl-auto=update.
--
-- REVERSÃO (perde os relatos lançados):
--   ALTER TABLE operations DROP COLUMN IF EXISTS completion_notes;

SET lock_timeout = '3s';

ALTER TABLE operations ADD COLUMN IF NOT EXISTS completion_notes TEXT;
