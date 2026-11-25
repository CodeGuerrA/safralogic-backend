package com.safralogic.backend.modules.producer;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.producer.api.mapper.ProducerApiMapperImpl;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.enums.DocumentType;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerMapperDetailsImpl;

/**
 * O documento nunca sai pela API: as duas respostas (a do controller e a do adaptador de leitura) mostram
 * a mesma máscara, no formato real de CPF e de CNPJ, vinda de uma fonte só.
 */
class DocumentMaskTest {

    private final ProducerApiMapperImpl apiMapper = new ProducerApiMapperImpl();
    private final ProducerMapperDetailsImpl detailsMapper = new ProducerMapperDetailsImpl();

    private Producer producer(DocumentType type) {
        return Producer.builder().id(1L).name("Ana").email("ana@fazenda.com").document("hash-que-nao-sai")
                .documentType(type).userId("ana").build();
    }

    private ProducerJpaEntity entity(DocumentType type) {
        return ProducerJpaEntity.builder().id(1L).name("Ana").email("ana@fazenda.com").document("hash-que-nao-sai")
                .documentType(type).userId("ana").build();
    }

    @Test
    void cpfIsMaskedLikeACpf_inBothResponses() {
        assertThat(apiMapper.toResponse(producer(DocumentType.CPF)).document()).isEqualTo("***.***.***-**");
        assertThat(detailsMapper.toDetails(entity(DocumentType.CPF), 0).document()).isEqualTo("***.***.***-**");
    }

    @Test
    void cnpjIsMaskedLikeACnpj_inBothResponses() {
        assertThat(apiMapper.toResponse(producer(DocumentType.CNPJ)).document()).isEqualTo("**.***.***/****-**");
        assertThat(detailsMapper.toDetails(entity(DocumentType.CNPJ), 0).document()).isEqualTo("**.***.***/****-**");
    }
}
