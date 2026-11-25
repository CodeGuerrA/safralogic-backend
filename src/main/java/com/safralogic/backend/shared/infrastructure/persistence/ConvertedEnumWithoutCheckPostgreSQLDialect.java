package com.safralogic.backend.shared.infrastructure.persistence;

import java.util.Collection;

import org.hibernate.dialect.PostgreSQLDialect;
import org.hibernate.engine.jdbc.dialect.spi.DialectResolutionInfo;
import org.hibernate.type.descriptor.jdbc.JdbcType;

/**
 * PostgreSQL sem o CHECK (... IN (...)) que o Hibernate 7 passou a gerar para enum gravado por
 * {@code AttributeConverter} ("What's new" do Hibernate 7.0, "Converted Enums and Check Constraints"; não há
 * opção para desligar). O projeto usa conversor justamente para não ter esse CHECK: com ddl-auto=update a
 * constraint nunca é recriada, e cada valor novo do enum passaria a violar o banco (memória
 * hibernate-check-de-enum). O enum com {@code @Enumerated} continua como era.
 *
 * <p>Sai quando o schema passar a ser versionado por migração (etapa 2 da migração para o Boot 4).
 */
public class ConvertedEnumWithoutCheckPostgreSQLDialect extends PostgreSQLDialect {

    public ConvertedEnumWithoutCheckPostgreSQLDialect() {
        super();
    }

    public ConvertedEnumWithoutCheckPostgreSQLDialect(DialectResolutionInfo info) {
        super(info);
    }

    /**
     * No Hibernate 7.4 chamam este método o enum convertido (EnumJavaType) e a coluna discriminadora de herança
     * (DiscriminatorColumnSecondPass); o projeto não usa herança com discriminador.
     */
    @Override
    public String getCheckCondition(String columnName, Collection<?> values, JdbcType jdbcType) {
        return null;
    }
}
