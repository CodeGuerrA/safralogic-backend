# Deploy das migrações V3 a V5 e reversão

Vale para o primeiro deploy com a Fase 2 (V3, V4) e a Fase 3a (V5). Só com o sim do Carlos, em cada ambiente.

## Antes

1. Backup: `pg_dump -Fc` do banco, guardado fora do servidor. É a reversão de último caso.
2. Conferir que o banco bate com a V1 (só leitura): `pg_dump --schema-only` comparado com
   `src/main/resources/db/migration/V1__baseline.sql`. Diferença fora dos índices e CHECK que a V2 trata: parar.
3. Rodar o bootstrap de novo (`db/bootstrap/bootstrap.sh`): cria os 15 schemas com o `safralogic_migrator` como
   dono e o `search_path` das roles. Idempotente.
4. Conferir `FLYWAY_USER`/`FLYWAY_PASSWORD` (migrator) e o datasource em `safralogic_app` no `.env`.

## Durante

5. Subir a versão nova. O Flyway roda V3 (5 FKs entre módulos saem, `lock_timeout` 5 s), V4 (índice
   `CONCURRENTLY`, fora de transação) e V5 (23 tabelas vão para o schema do módulo, só metadado). Se a V3 ou a V5
   falhar por `lock_timeout`, nada fica pela metade (cada uma é uma transação): subir de novo fora do pico.

## Depois (prova)

6. Histórico: `SELECT version, success FROM flyway_schema_history ORDER BY installed_rank` termina em 5, tudo `t`.
7. Nenhuma tabela da aplicação no `public`: `SELECT count(*) FROM pg_tables WHERE schemaname = 'public' AND
   tablename <> 'flyway_schema_history'` dá 0.
8. Telas: lista de fazendas e de produtores (usam `@Formula`), uma ficha de talhão, a sincronização do app. Log
   sem `relation ... does not exist` nem `permission denied`.

## Reversão

Quando: a prova falhou e não há correção rápida. Ordem:

1. Parar a versão nova.
2. Rodar, como o migrator: `psql -v ON_ERROR_STOP=1 -U safralogic_migrator -d safralogic -f db/rollback/reverter-v3-a-v5.sql`.
   Desfaz V5, V4 e V3 e devolve o histórico à V2. Repetível.
3. Se parar com "referências sem a linha do outro lado": a versão nova gravou referência a linha inexistente
   (sem FK, a recusa estava só na aplicação). As tabelas já voltaram ao `public`; decidir o que fazer com essas
   linhas e rodar o script de novo.
4. Subir a versão anterior.

Ensaio de 25/11/2026 (PostgreSQL 16 descartável, rodando como `safralogic_migrator`): V1 a V5 seguidas da reversão
dão o mesmo `pg_dump --schema-only` de V1 e V2 sozinhas (660 linhas, 0 diferença); a segunda execução não muda
nada; com uma fazenda apontando para produtor inexistente, a reversão para antes das FKs e não apaga a linha.
