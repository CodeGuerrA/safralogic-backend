package com.safralogic.backend.modules.producer.api.dto.request;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

import org.junit.jupiter.api.Test;

/** producers.whatsapp é varchar(255): texto maior tem de dar 400 no DTO, não 500 no banco. */
class ProducerRequestTextLimitsTest {

    private static final String TOO_LONG = "x".repeat(256);
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    /** Mensagem de cada campo violado, por nome do campo. */
    private <T> Map<String, String> violations(T request) {
        Map<String, String> result = new TreeMap<>();
        for (ConstraintViolation<T> violation : validator.validate(request)) {
            result.put(violation.getPropertyPath().toString(), violation.getMessage());
        }
        return result;
    }

    private static final String MESSAGE = "O WhatsApp deve ter no máximo 255 caracteres";

    @Test
    void should_RefuseWhatsappAbove255Characters_when_Creating() {
        CreateProducerRequest request = new CreateProducerRequest("João", "joao@x.com", TOO_LONG,
                "529.982.247-25", null);

        assertThat(violations(request)).containsEntry("whatsapp", MESSAGE);
    }

    @Test
    void should_RefuseWhatsappAbove255Characters_when_Updating() {
        UpdateProducerRequest request = new UpdateProducerRequest("João", "joao@x.com", TOO_LONG, null, null);

        assertThat(violations(request)).containsEntry("whatsapp", MESSAGE);
    }

    @Test
    void should_AcceptWhatsappWith255Characters() {
        UpdateProducerRequest request = new UpdateProducerRequest("João", "joao@x.com", "9".repeat(255), null, null);

        assertThat(violations(request)).isEmpty();
    }
}
