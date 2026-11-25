package com.safralogic.backend.shared.testsupport;

import org.testcontainers.containers.JdbcDatabaseContainer;

/**
 * O caminho de busca dos schemas dos módulos (Fase 3a) para os testes com PostgreSQL em container.
 *
 * <p>
 * Em produção, o {@code search_path} vem da role {@code safralogic_app} (db/bootstrap). O container conecta com o
 * usuário dele, sem esse caminho: o SQL nativo sem schema não acharia a tabela. O parâmetro {@code currentSchema} do
 * driver aceita a lista separada por vírgula (pgJDBC, {@code PGProperty.CURRENT_SCHEMA}).
 */
public final class ModuleSchemas {

    /** A mesma ordem do search_path do bootstrap. */
    public static final String SEARCH_PATH = "public,agrilibrary,agrocalculator,alert,cycle,farm,field,inventory,"
            + "operation,producer,reports,soilanalysis,sync,account,visit,zarc";

    private ModuleSchemas() {
    }

    public static String jdbcUrl(JdbcDatabaseContainer<?> container) {
        String url = container.getJdbcUrl();
        return url + (url.contains("?") ? "&" : "?") + "currentSchema=" + SEARCH_PATH;
    }
}
