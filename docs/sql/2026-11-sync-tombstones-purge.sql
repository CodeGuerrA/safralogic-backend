-- Limpeza das lápides do feed de sincronização (sync_tombstones) com mais de 180 dias.
--
-- O feed recusa (410) cursor emitido há mais de 180 dias, então lápide mais velha que isso não serve a ninguém.
-- O projeto não tem agendador (@EnableScheduling) nem Flyway: rode à mão, ou ponha num cron do banco, quando o Carlos mandar.
-- Em lotes para não segurar trava longa; repita até "DELETE 0".
-- Reversão: não há (a linha apagada era só um aviso de exclusão já vencido).

DELETE FROM sync_tombstones
 WHERE id IN (SELECT id FROM sync_tombstones WHERE deleted_at < LOCALTIMESTAMP - INTERVAL '180 days' LIMIT 5000);
