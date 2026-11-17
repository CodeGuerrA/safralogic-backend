package com.safralogic.backend.modules.zarc.api.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.safralogic.backend.modules.zarc.api.dto.request.ZarcProfileRequest;
import com.safralogic.backend.modules.zarc.api.dto.response.PlantingEvaluationResponse;
import com.safralogic.backend.modules.zarc.api.dto.response.PlantingWindowResponse;
import com.safralogic.backend.modules.zarc.api.dto.response.ZarcProfileResponse;
import com.safralogic.backend.modules.zarc.application.facade.FieldPlantingReader;
import com.safralogic.backend.modules.zarc.application.facade.FieldProfileWriter;
import com.safralogic.backend.modules.zarc.domain.model.SoilGroup;
import com.safralogic.backend.modules.zarc.domain.model.ZarcFieldProfile;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/api/v1/fields/{fieldId}")
@RequiredArgsConstructor
@Tag(name = "ZARC", description = "Zoneamento Agrícola de Risco Climático: janela de plantio do talhão")
public class ZarcController {

    private final FieldPlantingReader plantingReader;
    private final FieldProfileWriter profileWriter;

    @GetMapping("/planting-window")
    @Operation(summary = "Janela de plantio do talhão pelo ZARC", description = """
            Decêndios do ano com o risco de perda (20%, 30% ou 40%) para a cultura do talhão, no município da
            fazenda, no grupo de solo do laudo e em cada ciclo de cultivar. Só talhão da conta do usuário; o
            de outra conta responde 404. Quando falta dado, status diz o que faltou (sem cultura, município fora
            da tábua, laudo sem granulometria, solo arenoso demais para o ZARC, tábua ainda não carregada) e nenhuma janela é inventada.
            soilCode opcional: grupo de solo escolhido pelo técnico, no lugar do calculado do laudo.
            management opcional: SEQUEIRO ou IRRIGADO. managementLevel opcional: nível de manejo NM1 a NM4
            (1 a 4), que a tábua tem em soja, milho 2ª safra e trigo. Sem management nem managementLevel na consulta,
            valem os do perfil salvo do talhão (PUT /zarc-profile); sem perfil, SEQUEIRO e, onde há nível, o NM1 (o mais
            restritivo e o padrão do programa), com managementLevelAssumed verdadeiro. A resposta traz o manejo e
            o NM aplicados, os NM que existem e os manejos que a cultura tem no município.
            profile diz o perfil do talhão (saved falso quando ainda não foi salvo). plan (aditivo, opcional) traz o plano
            de plantio da safra em andamento (PUT /cycles/{cycleId}/planting-plan) com o veredito do ZARC sobre a
            data prevista; ausente sem safra ativa ou sem plano. O plano vale para a janela do perfil salvo: soilCode,
            management e managementLevel da consulta são simulação da tela e não mudam o veredito do plano.
            Fonte: Tábua de Risco do ZARC, dados abertos do MAPA (CC-BY).
            """)
    public ResponseEntity<PlantingWindowResponse> getPlantingWindow(
            @PathVariable Long fieldId,
            @RequestParam(required = false) Integer soilCode,
            @RequestParam(required = false) String management,
            @RequestParam(required = false) Integer managementLevel,
            @AuthenticationPrincipal Jwt jwt) {

        log.info("context=getPlantingWindow, fieldId={}", fieldId);

        SoilGroup informedSoil = ZarcInputs.optionalSoilGroup(soilCode);

        return ResponseEntity.ok(PlantingWindowResponse.from(plantingReader.view(fieldId,
                jwt.getSubject(), informedSoil, ZarcInputs.optionalManagement(management),
                ZarcInputs.managementLevel(managementLevel))));
    }

    @GetMapping("/planting-window/evaluation")
    @Operation(summary = "Avalia uma data de plantio contra a janela do talhão", description = """
            Para a tela usar ao vivo, antes de salvar: dada a data (yyyy-MM-dd) e o grupo de ciclo da cultivar
            (cultivarCycleCode, um dos que a janela mostra), devolve o decêndio da data (dec1 = 1 a 10 de janeiro, dec3 =
            21 ao fim do mês), o risco dele (20, 30, 40, ou 0 fora da janela) e o status: IN_WINDOW, OUT_OF_WINDOW ou
            UNAVAILABLE (reason diz o que faltou, inclusive CYCLE_NOT_IN_WINDOW quando o grupo não está na janela). Usa
            a mesma janela da tela: o perfil salvo do talhão, o solo do laudo e o município da fazenda. Não grava nada.
            Parâmetro faltando ou data inválida: 400. Talhão de outra conta: 404.
            """)
    public ResponseEntity<PlantingEvaluationResponse> evaluate(
            @PathVariable Long fieldId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam int cultivarCycleCode,
            @AuthenticationPrincipal Jwt jwt) {

        log.info("context=evaluatePlanting, fieldId={}", fieldId);
        return ResponseEntity.ok(PlantingEvaluationResponse.from(
                plantingReader.evaluate(fieldId, jwt.getSubject(), date, cultivarCycleCode)));
    }

    @PutMapping("/zarc-profile")
    @Operation(summary = "Salva o perfil ZARC do talhão (manejo e nível de manejo)", description = """
            O que o técnico decide uma vez e vale em toda janela do talhão: management (SEQUEIRO ou IRRIGADO) e
            managementLevel (NM 1 a 4, ou nulo para assumir o menor que a tábua tem). Idempotente: repetir o mesmo corpo
            deixa o mesmo estado. soilCode é o grupo de solo escolhido pelo técnico (nulo tira o solo salvo): o PUT substitui o
            perfil inteiro, então quem salva só o manejo manda também o soilCode atual. Vale na janela, no plano, na
            avaliação e no alerta quando o laudo não dá um grupo que a tábua da cultura usa. Manejo desconhecido, NM fora
            de 1 a 4 ou soilCode desconhecido: 400. Talhão de outra conta: 404.
            """)
    public ResponseEntity<ZarcProfileResponse> saveProfile(
            @PathVariable Long fieldId,
            @RequestBody ZarcProfileRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        log.info("context=saveZarcProfile, fieldId={}", fieldId);
        ZarcFieldProfile profile = new ZarcFieldProfile(
                ZarcInputs.requiredManagement(request.management()), ZarcInputs.managementLevel(request.managementLevel()),
                ZarcInputs.optionalSoilGroup(request.soilCode()));
        return ResponseEntity.ok(ZarcProfileResponse.saved(
                profileWriter.saveProfile(fieldId, jwt.getSubject(), profile)));
    }
}
