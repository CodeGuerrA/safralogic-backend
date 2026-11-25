# Documentação do SafraLogic Backend

Índice das pastas de `docs/`. Nada aqui é lido pela aplicação em tempo de execução.

## docs/plans

Desenhos e planos de implementação, em ordem cronológica. Dois deles foram revertidos e ficam só como registro histórico.

| Arquivo | Data | Assunto |
|---|---|---|
| `2026-03-28-agrofit-integration-design.md` | 28/03/2026 | Design da integração do AGROFIT (defensivos registrados no MAPA) como ferramenta do agente de IA. |
| `2026-03-28-agrofit-integration-plan.md` | 28/03/2026 | Plano passo a passo para implementar o `AgrofitTools` ao lado do RespondeAgro. |
| `2026-04-01-multi-agent-redesign.md` | 01/04/2026 | Design da correção de 4 defeitos do sistema multiagente (roteador, memória, eventos internos, anotação de ferramenta). |
| `2026-04-01-multi-agent-redesign-plan.md` | 01/04/2026 | Plano de implementação do redesenho multiagente. |
| `2026-04-02-agrotermos-semantic-layer-design.md` | 02/04/2026 | Design do AgroTermos como camada semântica das três APIs da Embrapa. Revertido em 19/08/2026: não descreve o sistema atual. |
| `2026-04-02-agrotermos-semantic-layer-impl.md` | 02/04/2026 | Plano de implementação do AgroTermos. Revertido em 19/08/2026: não executar. |
| `2026-04-02-ai-evolution-and-learning-strategy.md` | 02/04/2026 | Roteiro futuro para o agente de IA aprender com correções de agrônomos. |
| `2026-04-02-ai-module-intelligence-upgrade-design.md` | 02/04/2026 | Design da correção de 7 defeitos de orquestração do módulo de IA (prompts, modelos, memória). |
| `2026-04-02-ai-module-intelligence-upgrade-plan.md` | 02/04/2026 | Plano de implementação dessa correção do módulo de IA. |
| `2026-08-17-farm-geolocation-sp1-design.md` | 17/08/2026 | Design da coordenada própria da fazenda (SP-1) e do uso dela pelo módulo de clima. |
| `2026-08-17-farm-geolocation-sp1-plan.md` | 17/08/2026 | Plano de implementação da coordenada da fazenda. |
| `2026-09-17-backlog-calculadora-e-extracao-laudo.md` | 17/09/2026 | Backlog de cards para ampliar a calculadora agronômica e a extração do laudo de solo. |
| `2026-10-05-backlog-interface.md` | 05/10/2026 | Backlog de cards de interface (barra lateral, responsividade, modais). Trata do frontend. |

## docs/superpowers/plans

| Arquivo | Data | Assunto |
|---|---|---|
| `2026-08-26-extracao-analise-solo.md` | 26/08/2026 | Plano da extração do laudo de análise de solo em PDF, com saída tipada do Spring AI e gravação por profundidade. |

## docs/sql

Histórico dos scripts de banco aplicados à mão até 25/11/2026. Desde a Fase 1 do Flyway, o schema muda só por `src/main/resources/db/migration`: o que estes scripts criavam está na `V1__baseline.sql` e na `V2__scripts_manuais_pendentes.sql`, que aplica de forma idempotente o que nem todo banco tinha. Não rode estes arquivos num banco novo; a limpeza de lápides continua valendo como reserva.

| Arquivo | O que faz | Quando rodar |
|---|---|---|
| `2026-11-agri-library-unique-name.sql` | Cria o índice único parcial do nome do item da biblioteca agrícola, por conta e só entre os ativos, sem diferenciar maiúsculas. | Uma vez, em transação; para com erro se já houver nome repetido. O Hibernate não cria este índice. |
| `2026-11-cycle-one-active-per-field.sql` | Cria o índice único parcial que garante no máximo uma safra ativa por talhão. | Uma vez, em transação; para com erro se já houver talhão com duas safras ativas. O Hibernate não cria este índice. |
| `2026-11-orphan-operations-and-legacy-diagnosis.sql` | Desativa operações ativas de talhão já excluído e troca o código cru do diagnóstico da visita pelo rótulo antigo. | Uma vez, em transação, depois de conferir com os `SELECT` do fim do arquivo. |
| `2026-11-producer-unique-per-account.sql` | Troca a unicidade de CPF/CNPJ e e-mail do produtor de global para por conta (`user_id`). | Antes ou junto do deploy que traz a entidade nova, em uma transação; o Hibernate cria a constraint nova mas não apaga a antiga. |
| `2026-11-producer-unique-among-active.sql` | Troca a unicidade de CPF/CNPJ e e-mail do produtor por índices únicos parciais: por conta e só entre os ativos, para o produtor excluído liberar os dois. | Depois de `2026-11-producer-unique-per-account.sql`, em uma transação; para com erro se já houver repetição entre ativos. O Hibernate não cria estes índices. |
| `2026-11-report-status.sql` | Bloco 1: colunas de situação do relatório em segundo plano. Bloco 2: índice do feed com a nova expressão. | Bloco 1 antes ou junto do deploy; bloco 2 depois do backend novo no ar, um comando por vez, fora de transação. |
| `2026-11-sync-backfill-created-at.sql` | Preenche `created_at` das operações e camadas de laudo antigas. | Uma vez, depois do deploy que cria as colunas. Idempotente. |
| `2026-11-sync-feed-indexes.sql` | Cria os índices do feed de sincronização (`CONCURRENTLY`). | Um comando por vez, fora de transação. Idempotente. |
| `2026-11-sync-tombstones-purge.sql` | Apaga lápides de sincronização com mais de 180 dias, em lotes de 5.000. | Reserva: a aplicação já limpa todo dia às 3h30 (`SyncTombstonePurgeJob`). À mão só se a rotina ficou parada; repetir até `DELETE 0`. |

Leia o cabeçalho de cada script antes de rodar: ele traz o motivo, o bloqueio esperado e a reversão.

## docs/keycloak

| Arquivo | O que faz | Quando rodar |
|---|---|---|
| `harden-existing-realm.sh` | Dá à conta de serviço do `safralogic-client` o papel `manage-users` (é com ela que o backend cria usuário e troca senha), liga a proteção de força bruta no login e define a política de senha. | Uma vez em cada Keycloak cujo realm foi criado antes de novembro de 2026, com a stack de pé e antes de subir o backend novo. Realm novo já nasce assim pelo `keycloak/realm-export.json`. Pode repetir. |
