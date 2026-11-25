package com.safralogic.backend.shared.infrastructure.persistence;

import java.util.Collection;

import org.hibernate.dialect.H2Dialect;
import org.hibernate.engine.jdbc.dialect.spi.DialectResolutionInfo;
import org.hibernate.type.descriptor.jdbc.JdbcType;

/** O H2 dos testes com a mesma regra do banco de produção: ver {@link ConvertedEnumWithoutCheckPostgreSQLDialect}. */
public class ConvertedEnumWithoutCheckH2Dialect extends H2Dialect {

    public ConvertedEnumWithoutCheckH2Dialect() {
        super();
    }

    public ConvertedEnumWithoutCheckH2Dialect(DialectResolutionInfo info) {
        super(info);
    }

    @Override
    public String getCheckCondition(String columnName, Collection<?> values, JdbcType jdbcType) {
        return null;
    }
}
