-- Callback do Flyway: roda depois de todo migrate bem-sucedido, como o usuário do Flyway (o dono da tabela).
--
-- A aplicação não lê nem escreve o histórico das migrações. O grant padrão do bootstrap dá CRUD ao safralogic_app
-- em toda tabela que o migrator cria, inclusive esta; sem o REVOKE, um SQL injection na aplicação poderia apagar a
-- linha de uma migração (que rodaria de novo) ou trocar o checksum. Banco sem o bootstrap não tem a role: nada a fazer.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'safralogic_app') THEN
        REVOKE ALL ON flyway_schema_history FROM safralogic_app;
    END IF;
END
$$;
