package com.safralogic.backend.modules.operation.api.dto.request;

import java.io.IOException;
import java.math.BigDecimal;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.deser.std.StdDeserializer;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;

/**
 * Custo do corpo da edição, para distinguir três casos que um {@code BigDecimal} nulo confunde: campo ausente
 * (o componente fica {@code null} e a edição mantém o custo), {@code null} explícito ({@code amount} nulo: limpa)
 * e valor (troca). O app do celular não manda o campo, e editar por ele não pode zerar o custo.
 *
 * <p>
 * Sem dependência nova: o desserializador devolve o marcador no {@code getNullValue} e deixa o ausente em
 * {@code null}. {@code Optional} não serve, porque o Jackson mapeia ausente e nulo explícito para o mesmo vazio.
 */
@JsonDeserialize(using = CostValue.Deserializer.class)
public record CostValue(
        @DecimalMin(value = "0.00", message = "O custo não pode ser negativo.") @Digits(integer = 10, fraction = 2, message = "O custo deve ter até 10 dígitos inteiros e 2 casas decimais (centavos).") BigDecimal amount) {

    static final class Deserializer extends StdDeserializer<CostValue> {

        private static final long serialVersionUID = 1L;

        Deserializer() {
            super(CostValue.class);
        }

        @Override
        public CostValue deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            return new CostValue(context.readValue(parser, BigDecimal.class));
        }

        /** JSON {@code null} explícito: limpar o custo. */
        @Override
        public CostValue getNullValue(DeserializationContext context) {
            return new CostValue(null);
        }

        /** Propriedade ausente: manter o custo (o padrão do Jackson devolveria o valor de {@code null} acima). */
        @Override
        public Object getAbsentValue(DeserializationContext context) {
            return null;
        }
    }
}
