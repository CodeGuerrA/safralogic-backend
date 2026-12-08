package com.safralogic.backend.modules.soilanalysis.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.farm.application.facade.FarmReader;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.facade.FieldReader;
import com.safralogic.backend.modules.field.domain.dto.FieldSummary;
import com.safralogic.backend.modules.producer.application.facade.ProducerReader;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.soilanalysis.domain.model.PersonalDataTerms;

/** Os nomes do talhão saem das fachadas dos módulos donos, pelo usuário: nada de repositório alheio. */
@ExtendWith(MockitoExtension.class)
class SoilReportPersonalTermsLoaderTest {

    @Mock private FieldReader fieldReader;
    @Mock private FarmReader farmReader;
    @Mock private ProducerReader producerReader;

    private SoilReportPersonalTermsLoader loader() {
        return new SoilReportPersonalTermsLoader(fieldReader, farmReader, producerReader);
    }

    @Test
    void load_fieldOfAFarmWithProducer_bringsTheProducerAndTheFarmNames() {
        given(fieldReader.findFieldById(9L, "u1")).willReturn(new FieldSummary(9L, 3L, "Soja"));
        given(farmReader.findFarmById(3L, "u1")).willReturn(Farm.builder().id(3L).name("Fazenda Boa Vista")
                .producerId(5L).build());
        given(producerReader.findProducerById(5L, "u1")).willReturn(Producer.builder().id(5L)
                .name("José Pereira da Silva").build());

        PersonalDataTerms terms = loader().load(9L, "u1");

        assertThat(terms.phrases()).contains("José Pereira da Silva", "José Pereira", "Fazenda Boa Vista",
                "Boa Vista");
    }

    @Test
    void load_farmWithoutProducer_bringsOnlyTheFarmName() {
        given(fieldReader.findFieldById(9L, "u1")).willReturn(new FieldSummary(9L, 3L, null));
        given(farmReader.findFarmById(3L, "u1")).willReturn(Farm.builder().id(3L).name("Sítio Santa Luzia").build());

        PersonalDataTerms terms = loader().load(9L, "u1");

        assertThat(terms.phrases()).containsExactly("Sítio Santa Luzia", "Santa Luzia");
        verifyNoInteractions(producerReader);
    }

    @Test
    void load_withoutField_searchesOnlyThePatterns() {
        assertThat(loader().load(null, "u1").isEmpty()).isTrue();
        verifyNoInteractions(fieldReader, farmReader, producerReader);
    }
}
