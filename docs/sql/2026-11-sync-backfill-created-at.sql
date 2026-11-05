-- Preenchimento das datas das linhas antigas (Onda 1a do offline). Destino: docs/sql/2026-11-sync-backfill-created-at.sql
--
-- O projeto não usa Flyway: com spring.jpa.hibernate.ddl-auto=update as colunas novas
-- (operations.created_at/updated_at e soil_analysis_layers.created_at/updated_at) entram sozinhas,
-- anuláveis. Linha gravada ANTES da mudança fica com as duas nulas. O feed lê
-- COALESCE(updated_at, created_at, '1970-01-01'), então o preenchimento não é exigido para funcionar:
-- só dá uma data real para ordenar e mostrar. Rodar uma vez, depois do deploy que sobe as colunas, quando o Carlos mandar.
-- Idempotente (só toca linha com created_at nulo); não mexe em updated_at.
--
-- operations não guarda quando foi criada: o valor é a data do PREENCHIMENTO, não a da criação real.
-- Camadas herdam a criação do laudo a que pertencem.
-- Reversão: UPDATE operations SET created_at = NULL WHERE created_at = <valor>; idem em camadas. Nada é apagado.

BEGIN;
SET LOCAL lock_timeout = '5s';

UPDATE operations SET created_at = LOCALTIMESTAMP WHERE created_at IS NULL;

UPDATE soil_analysis_layers l
   SET created_at = COALESCE((SELECT a.created_at FROM soil_analyses a WHERE a.id = l.soil_analysis_id), LOCALTIMESTAMP)
 WHERE l.created_at IS NULL;

SELECT (SELECT count(*) FROM operations WHERE created_at IS NULL)           AS operations_sem_data,
       (SELECT count(*) FROM soil_analysis_layers WHERE created_at IS NULL) AS camadas_sem_data;
COMMIT;
