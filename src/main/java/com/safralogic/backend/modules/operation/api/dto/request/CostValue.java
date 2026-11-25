package com.safralogic.backend.modules.operation.api.dto.request;

import java.math.BigDecimal;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.deser.std.StdDeserializer;

/**
 * Custo do corpo da edição, para distinguir três casos que um {@code BigDecimal} nulo confunde: campo ausente
 * (o componente fica {@code null} e a edição mantém o custo), {@code null} explícito ({@code amount} nulo: limpa)
 * e valor (troca). O app do celular não manda o campo, e editar por ele não pode zerar o custo.
 *
 * <p>
 * Sem dependência nova: o desserializador devolve o marcador no {@code getNullValue} e deixa o ausente em
 * {@code null}. {@code Optional} não serve, porque o Jackson mapeia ausente e nulo explícito para o mesmo vazio.
 *
 * <p>
 * Anotação e desserializador do Jackson 3 ({@code tools.jackson}): no Boot 4 é ele que lê o corpo HTTP, e a
 * anotação do pacote do Jackson 2 seria ignorada (o custo voltava 400 e o {@code null} não limpava).
 */
@JsonDeserialize(using = CostValue.Deserializer.class)
public record CostValue(
        @ValidCost BigDecimal amount) {

    static final class Deserializer extends StdDeserializer<CostValue> {

        Deserializer() {
            super(CostValue.class);
        }

        @Override
        public CostValue deserialize(JsonParser parser, DeserializationContext context) {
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
