-- Fase 2 do isolamento do banco: cortar as chaves estrangeiras que cruzam a fronteira entre módulos.
--
-- Por que: cada módulo passa a guardar só o ID do outro (talhão, fazenda, produtor, item da biblioteca), sem
-- associação JPA e sem chave estrangeira. Quem grava confere na aplicação que o outro lado existe e é do usuário,
-- pela porta do módulo dono. É o que deixa a Fase 3 (um schema e um usuário por módulo) possível: uma FK entre
-- schemas de módulos diferentes é acoplamento escondido (principios/database-isolation.md, "Sem FK entre schemas").
--
-- Quais (as cinco que cruzam módulo; a visit_diagnostic_item.visit_id fica, é do mesmo módulo):
--   operations.field_id               -> fields            (operation -> field)
--   cycles.field_id                   -> fields            (cycle -> field)
--   fields.farm_id                    -> farms             (field -> farm)
--   farms.producer_id                 -> producers         (farm -> producer)
--   visit_diagnostic_item.agrilibrary_id -> agricultural_library (visit -> agrilibrary)
--
-- Segurança do comando: DROP CONSTRAINT só mexe no catálogo (não reescreve nem varre a tabela), mas pede trava
-- exclusiva nas duas tabelas por um instante. O lock_timeout de 5 s faz a migração falhar em vez de enfileirar
-- atrás de uma transação longa e travar todo mundo atrás dela; basta subir de novo. IF EXISTS torna a migração
-- repetível (banco que já teve a chave derrubada à mão passa sem mudar nada).
--
-- Índices: as colunas de ID já têm índice na frente (idx_operations_field_id_active, idx_cycles_field_id_status,
-- idx_fields_farm_id_active, idx_farms_producer_id_active). Só visit_diagnostic_item.agrilibrary_id não tinha;
-- o índice dela está na V4, que roda fora de transação por causa do CREATE INDEX CONCURRENTLY.
--
-- Reversão: a V3 só remove restrições, nenhum dado. Para voltar, recriar as cinco FKs com ADD CONSTRAINT ... NOT VALID
-- e VALIDATE CONSTRAINT depois (valida sem trava longa). Antes, conferir que nenhuma linha ficou órfã.

SET LOCAL lock_timeout = '5s';

ALTER TABLE public.operations DROP CONSTRAINT IF EXISTS fk6sev2cyjkikelgyuk3j0x4dpl;
ALTER TABLE public.cycles DROP CONSTRAINT IF EXISTS fkljwid3dmm7myn3lxj6445jfcn;
ALTER TABLE public.fields DROP CONSTRAINT IF EXISTS fkomv5dbq49wptvwmnlhg4ieubh;
ALTER TABLE public.farms DROP CONSTRAINT IF EXISTS fkkdi4rgtd2dbguvad94b2ynhky;
ALTER TABLE public.visit_diagnostic_item DROP CONSTRAINT IF EXISTS fk_visit_diagnostic_item_agrilibrary;
