-- Limpeza das lápides do feed de sincronização (sync_tombstones) com mais de 180 dias.
--
-- O feed recusa (410) cursor emitido há mais de 180 dias, então lápide mais velha que isso não serve a ninguém.
-- A aplicação já faz essa limpeza sozinha, todo dia às 3h30 de Brasília (SyncTombstonePurgeJob). Este script é a
-- reserva para rodar à mão, quando o Carlos mandar: backend parado por muito tempo ou tabela que cresceu demais.
-- Em lotes para não segurar trava longa; repita até "DELETE 0".
-- Reversão: não há (a linha apagada era só um aviso de exclusão já vencido).

DELETE FROM sync_tombstones
 WHERE id IN (SELECT id FROM sync_tombstones WHERE deleted_at < LOCALTIMESTAMP - INTERVAL '180 days' LIMIT 5000);
