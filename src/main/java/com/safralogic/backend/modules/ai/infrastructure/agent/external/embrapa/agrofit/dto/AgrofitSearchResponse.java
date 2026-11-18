package com.safralogic.backend.modules.ai.infrastructure.agent.external.embrapa.agrofit.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AgrofitSearchResponse(
                @JsonProperty("numero_registro") String numeroRegistro,
                @JsonFormat(with = JsonFormat.Feature.ACCEPT_SINGLE_VALUE_AS_ARRAY) @JsonProperty("marca_comercial") List<String> marcaComercial,
                @JsonProperty("titular_registro") String titularRegistro,
                @JsonFormat(with = JsonFormat.Feature.ACCEPT_SINGLE_VALUE_AS_ARRAY) @JsonProperty("classe_categoria_agronomica") List<String> classeCategoriaAgronomica,
                @JsonProperty("ingrediente_ativo") List<String> ingredienteAtivo,
                @JsonProperty("formulacao") String formulacao,
                @JsonFormat(with = JsonFormat.Feature.ACCEPT_SINGLE_VALUE_AS_ARRAY) @JsonProperty("modo_acao") List<String> modoAcao,
                @JsonFormat(with = JsonFormat.Feature.ACCEPT_SINGLE_VALUE_AS_ARRAY) @JsonProperty("tecnica_aplicacao") List<String> tecnicaAplicacao,
                @JsonProperty("indicacao_uso") List<IndicacaoUsoJson> indicacaoUso,
                @JsonProperty("classificacao_toxicologica") String classificacaoToxicologica,
                @JsonProperty("classificacao_ambiental") String classificacaoAmbiental,
                @JsonProperty("documento_cadastrado") List<DocumentoJson> documentoCadastrado) {
        @JsonIgnoreProperties(ignoreUnknown = true)
        public record DocumentoJson(
                        @JsonProperty("descricao") String descricao,
                        @JsonProperty("tipo_documento") String tipoDocumento,
                        @JsonProperty("url") String url) {
        }

        @JsonIgnoreProperties(ignoreUnknown = true)
        public record IndicacaoUsoJson(
                        @JsonProperty("cultura") String cultura,
                        @JsonProperty("praga_nome_cientifico") String pragaNomeCientifico,
                        @JsonFormat(with = JsonFormat.Feature.ACCEPT_SINGLE_VALUE_AS_ARRAY) @JsonProperty("praga_nome_comum") List<String> pragaNomeComum) {
        }
}
