package com.safralogic.backend.modules.ai.infrastructure.external.embrapa.agrofit;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AgrofitSearchResponse(
        @JsonProperty("numero_registro") String numeroRegistro,
        @JsonFormat(with = JsonFormat.Feature.ACCEPT_SINGLE_VALUE_AS_ARRAY)
        @JsonProperty("marca_comercial") List<String> marcaComercial,
        @JsonProperty("titular_registro") String titularRegistro,
        @JsonFormat(with = JsonFormat.Feature.ACCEPT_SINGLE_VALUE_AS_ARRAY)
        @JsonProperty("classe_categoria_agronomica") List<String> classeCategoriaAgronomica,
        @JsonFormat(with = JsonFormat.Feature.ACCEPT_SINGLE_VALUE_AS_ARRAY)
        @JsonProperty("ingrediente_ativo") List<String> ingredienteAtivo,
        @JsonProperty("indicacao_uso") List<IndicacaoUsoJson> indicacaoUso,
        @JsonProperty("classificacao_toxicologica") String classificacaoToxicologica,
        @JsonProperty("classificacao_ambiental") String classificacaoAmbiental
) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record IndicacaoUsoJson(
            @JsonProperty("cultura") String cultura,
            @JsonFormat(with = JsonFormat.Feature.ACCEPT_SINGLE_VALUE_AS_ARRAY)
            @JsonProperty("praga_nome_comum") List<String> pragaNomeComum
    ) {}
}
