package com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.ParameterizedType;
import java.math.BigDecimal;
import java.util.List;

import org.hibernate.boot.Metadata;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.type.BasicType;
import org.hibernate.type.descriptor.java.JavaType;
import org.hibernate.type.format.jackson.JacksonJsonFormatMapper;
import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;
import com.safralogic.backend.modules.soilanalysis.domain.enums.PlausibleRange;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ReconciledIndex;
import com.safralogic.backend.modules.soilanalysis.domain.model.IndexCheck;
import com.safralogic.backend.modules.soilanalysis.domain.model.OutOfRangeValue;

/**
 * A coluna index_checks guarda List<IndexCheck> em jsonb. Se o Hibernate
 * perdesse o tipo genérico, os elementos voltariam como LinkedHashMap e
 * quebrariam só na leitura, em runtime. O teste usa o tipo que o próprio
 * mapeamento resolve e o format mapper que o Hibernate usa, sem banco.
 */
class SoilAnalysisLayerJpaEntityJsonTest {

    @Test
    void indexChecks_roundTripPeloFormatMapperDoHibernate_voltaComoIndexCheck() {
        StandardServiceRegistry registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.dialect", "com.safralogic.backend.shared.infrastructure.persistence.ConvertedEnumWithoutCheckPostgreSQLDialect")
                .applySetting("hibernate.boot.allow_jdbc_metadata_access", "false")
                .build();
        try {
            Metadata metadata = new MetadataSources(registry)
                    .addAnnotatedClass(SoilAnalysisLayerJpaEntity.class)
                    .buildMetadata();
            BasicType<?> type = (BasicType<?>) metadata
                    .getEntityBinding(SoilAnalysisLayerJpaEntity.class.getName())
                    .getProperty("indexChecks")
                    .getType();
            @SuppressWarnings("unchecked")
            JavaType<List<IndexCheck>> javaType = (JavaType<List<IndexCheck>>) type.getJavaTypeDescriptor();
            // Prova de que o genérico não se perdeu no mapeamento: é o que decide
            // se o Jackson monta IndexCheck ou LinkedHashMap.
            assertThat(javaType.getJavaType()).isInstanceOf(ParameterizedType.class);
            assertThat(((ParameterizedType) javaType.getJavaType()).getActualTypeArguments())
                    .containsExactly(IndexCheck.class);

            JacksonJsonFormatMapper mapper = new JacksonJsonFormatMapper();

            List<IndexCheck> original = List.of(new IndexCheck(
                    ReconciledIndex.ALUMINUM_SATURATION, new BigDecimal("90.43"),
                    new BigDecimal("73.2"), new BigDecimal("23.539"), ConsistencyStatus.DIVERGENT));

            String json = mapper.toString(original, javaType, null);
            List<IndexCheck> read = mapper.fromString(json, javaType, null);

            assertThat(read).hasSize(1);
            assertThat(read.get(0)).isInstanceOf(IndexCheck.class);
            assertThat(read.get(0).index()).isEqualTo(ReconciledIndex.ALUMINUM_SATURATION);
            assertThat(read.get(0).calculated()).isEqualByComparingTo("90.43");
            assertThat(read.get(0).status()).isEqualTo(ConsistencyStatus.DIVERGENT);
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }

    /** Mesma garantia para out_of_range_values, incluindo a lista aninhada de unidades. */
    @Test
    void outOfRangeValues_roundTripPeloFormatMapperDoHibernate_voltaComoOutOfRangeValue() {
        StandardServiceRegistry registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.dialect", "com.safralogic.backend.shared.infrastructure.persistence.ConvertedEnumWithoutCheckPostgreSQLDialect")
                .applySetting("hibernate.boot.allow_jdbc_metadata_access", "false")
                .build();
        try {
            Metadata metadata = new MetadataSources(registry)
                    .addAnnotatedClass(SoilAnalysisLayerJpaEntity.class)
                    .buildMetadata();
            BasicType<?> type = (BasicType<?>) metadata
                    .getEntityBinding(SoilAnalysisLayerJpaEntity.class.getName())
                    .getProperty("outOfRangeValues")
                    .getType();
            @SuppressWarnings("unchecked")
            JavaType<List<OutOfRangeValue>> javaType =
                    (JavaType<List<OutOfRangeValue>>) type.getJavaTypeDescriptor();
            assertThat(((ParameterizedType) javaType.getJavaType()).getActualTypeArguments())
                    .containsExactly(OutOfRangeValue.class);

            JacksonJsonFormatMapper mapper = new JacksonJsonFormatMapper();

            List<OutOfRangeValue> original = List.of(new OutOfRangeValue(
                    PlausibleRange.POTASSIUM, new BigDecimal("117"), new BigDecimal("0"),
                    new BigDecimal("3"), List.of("MG_DM3")));

            List<OutOfRangeValue> read = mapper.fromString(
                    mapper.toString(original, javaType, null), javaType, null);

            assertThat(read).singleElement().isInstanceOf(OutOfRangeValue.class).satisfies(v -> {
                assertThat(v.attribute()).isEqualTo(PlausibleRange.POTASSIUM);
                assertThat(v.value()).isEqualByComparingTo("117");
                assertThat(v.suspectedUnits()).containsExactly("MG_DM3");
            });
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }
}
