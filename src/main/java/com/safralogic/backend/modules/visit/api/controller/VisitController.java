package com.safralogic.backend.modules.visit.api.controller;

import java.io.IOException;
import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import java.time.Instant;
import jakarta.validation.Valid;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.core.io.InputStreamResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import com.safralogic.backend.modules.storage.domain.util.MediaTypeUtils;
import com.safralogic.backend.modules.visit.api.dto.request.CreateVisitRequest;
import com.safralogic.backend.modules.visit.api.dto.request.FinalizeVisitRequest;
import com.safralogic.backend.modules.visit.api.dto.request.UpdateVisitRequest;
import com.safralogic.backend.modules.visit.api.dto.response.VisitResponse;
import com.safralogic.backend.modules.visit.api.mapper.VisitApiMapper;
import com.safralogic.backend.modules.visit.application.facade.VisitModuleFacade;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.CreateVisitResult;
import com.safralogic.backend.modules.visit.domain.dto.FinalizeVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.dto.UpdateVisitDomainRequest;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.shared.exception.dto.AdvancedErrorResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Visits", description = "Endpoints para gerenciamento de Visitas Técnicas nos talhões")
public class VisitController {

        private static final Map<String, String> SORT_CONTRACT_TO_FIELD = Map.of(
                        "horaInicio", "startTime",
                        "dataFim", "endDate",
                        "horaFim", "endTime",
                        "diagnostico", "diagnosis",
                        "atividades", "activities",
                        "proximasEtapas", "nextSteps",
                        "usuarioId", "userId",
                        "fotos", "photos");

        private final VisitModuleFacade facade;
        private final VisitApiMapper mapper;

        @PostMapping("/fields/{fieldId}/visits")
        @Operation(summary = "Criar visita", description = "Cria uma nova visita técnica. horaInicio é registrado automaticamente. Requer ciclo ativo no talhão. Com clientRequestId, o reenvio não duplica: devolve 200 com a visita já criada.")
        @ApiResponses({
                        @ApiResponse(responseCode = "201", description = "Visita criada", content = @Content(schema = @Schema(implementation = VisitResponse.class))),
                        @ApiResponse(responseCode = "200", description = "clientRequestId já usado por este usuário: devolve a visita existente, sem criar outra", content = @Content(schema = @Schema(implementation = VisitResponse.class))),
                        @ApiResponse(responseCode = "409", description = "clientRequestId já usado por visita de outro talhão ou já excluída", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Talhão não encontrado", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "422", description = "Talhão sem ciclo ativo", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<VisitResponse> createVisit(
                        @Parameter(description = "ID do talhão", required = true) @PathVariable Long fieldId,
                        @RequestBody @Valid CreateVisitRequest request,
                        @AuthenticationPrincipal Jwt jwt) {

                String userId = jwt.getSubject();
                log.info("Criando visita: fieldId={}, userId={}", fieldId, userId);

                CreateVisitDomainRequest domainRequest = new CreateVisitDomainRequest(
                                fieldId, userId, request.title(), request.date(),
                                request.diagnosis(), request.activities(), request.nextSteps(),
                                mapper.toDomainRequests(request.diagnosticItems()), request.clientRequestId(),
                                request.cycleId(), request.startedAt() == null ? null : request.startedAt().toInstant());

                CreateVisitResult result = facade.createVisit(domainRequest);
                Visit visit = result.visit();
                if (!result.created()) {
                        log.info("Visita já existente devolvida: id={}", visit.getId());
                        return ResponseEntity.ok(mapper.toResponse(visit));
                }
                log.info("Visita criada: id={}", visit.getId());
                return ResponseEntity.status(HttpStatus.CREATED).body(mapper.toResponse(visit));
        }

        @GetMapping("/visits")
    @Operation(summary = "Listar visitas do usuário", description = "Lista paginada (20 por página, da mais recente para a mais antiga) das visitas de todos os talhões do usuário. Filtros opcionais: fieldId, from e to (datas inclusivas, yyyy-MM-dd).")
    @ApiResponses({
                    @ApiResponse(responseCode = "200", description = "Lista retornada"),
                    @ApiResponse(responseCode = "404", description = "fieldId de talhão que não é do usuário", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
    })
    public ResponseEntity<Page<VisitResponse>> listVisits(
                    @Parameter(description = "Filtra por talhão (opcional)") @RequestParam(required = false) Long fieldId,
                    @Parameter(description = "Data inicial, inclusiva (opcional)") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                    @Parameter(description = "Data final, inclusiva (opcional)") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                    @ParameterObject @PageableDefault(size = 20, sort = { "date", "startTime", "id" }, direction = Sort.Direction.DESC) Pageable pageable,
                    @AuthenticationPrincipal Jwt jwt) {

            log.debug("Listando visitas do usuário: fieldId={}, from={}, to={}", fieldId, from, to);
            Page<VisitResponse> response = facade.listByOwner(jwt.getSubject(), fieldId, from, to, sortByFieldNames(pageable))
                            .map(mapper::toResponse);
            return ResponseEntity.ok(response);
    }

    @GetMapping("/cycles/{cycleId}/visits")
        @Operation(summary = "Listar visitas do ciclo", description = "Lista paginada de visitas de um ciclo de cultura.")
        @ApiResponse(responseCode = "200", description = "Lista retornada")
        public ResponseEntity<Page<VisitResponse>> listVisitsByCycle(
                        @Parameter(description = "ID do ciclo", required = true) @PathVariable Long cycleId,
                        @Parameter(hidden = true) Pageable pageable,
                        @AuthenticationPrincipal Jwt jwt) {

                log.debug("Listando visitas do ciclo: cycleId={}", cycleId);
                Page<VisitResponse> response = facade.listByCycle(cycleId, sortByFieldNames(pageable), jwt.getSubject()).map(mapper::toResponse);
                return ResponseEntity.ok(response);
        }

        @GetMapping("/fields/{fieldId}/visits")
        @Operation(summary = "Listar visitas", description = "Lista paginada de visitas técnicas do talhão, ordenada por data e hora decrescente.")
        @ApiResponse(responseCode = "200", description = "Lista retornada")
        public ResponseEntity<Page<VisitResponse>> listVisitsByField(
                        @Parameter(description = "ID do talhão", required = true) @PathVariable Long fieldId,
                        @Parameter(hidden = true) Pageable pageable,
                        @AuthenticationPrincipal Jwt jwt) {

                log.debug("Listando visitas: fieldId={}", fieldId);
                Page<VisitResponse> response = facade.listByField(fieldId, sortByFieldNames(pageable), jwt.getSubject()).map(mapper::toResponse);
                return ResponseEntity.ok(response);
        }

        @GetMapping("/visits/{id}")
        @Operation(summary = "Buscar visita", description = "Retorna os detalhes de uma visita técnica pelo ID.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Visita encontrada"),
                        @ApiResponse(responseCode = "404", description = "Visita não encontrada", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<VisitResponse> findById(
                        @Parameter(description = "ID da visita", required = true) @PathVariable Long id,
                        @AuthenticationPrincipal Jwt jwt) {

                log.debug("Buscando visita: id={}", id);
                return ResponseEntity.ok(mapper.toResponse(facade.findById(id, jwt.getSubject())));
        }

        @PutMapping("/visits/{id}/finalize")
        @Operation(summary = "Finalizar visita", description = "Encerra a visita técnica. horaFim é registrado automaticamente, ou vem de finishedAt (hora do aparelho, corpo opcional). Aceita If-Match (412 se a visita mudou). Idempotente: reenviar para visita já finalizada devolve 200 com a visita como está, sem alterá-la.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Visita finalizada (ou já estava finalizada)"),
                        @ApiResponse(responseCode = "404", description = "Visita não encontrada", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<VisitResponse> finalizeVisit(
                        @Parameter(description = "ID da visita", required = true) @PathVariable Long id,
                        @RequestBody(required = false) @Valid FinalizeVisitRequest request,
                        @AuthenticationPrincipal Jwt jwt) {

                log.info("Finalizando visita: id={}", id);
                Instant finishedAt = request == null || request.finishedAt() == null ? null
                                : request.finishedAt().toInstant();
                Visit finalized = facade.finalizeVisit(new FinalizeVisitDomainRequest(id, finishedAt), jwt.getSubject());
                log.info("Visita finalizada: id={}, horaFim={}", id, finalized.getEndTime());
                return ResponseEntity.ok(mapper.toResponse(finalized));
        }

        @PutMapping("/visits/{id}")
        @Operation(summary = "Atualizar visita", description = "Edita todos os dados de uma visita técnica (full update — todos os campos obrigatórios).")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Visita atualizada"),
                        @ApiResponse(responseCode = "400", description = "Dados da requisição inválidos", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Visita não encontrada", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<VisitResponse> updateVisit(
                        @Parameter(description = "ID da visita", required = true) @PathVariable Long id,
                        @RequestBody @Valid UpdateVisitRequest request,
                        @AuthenticationPrincipal Jwt jwt) {

                String userId = jwt.getSubject();
                log.info("Atualizando visita: id={}, userId={}", id, userId);

                UpdateVisitDomainRequest domainRequest = new UpdateVisitDomainRequest(
                                id, request.title(), request.diagnosis(),
                                request.activities(), request.nextSteps(),
                                mapper.toDomainRequests(request.diagnosticItems()),
                                request.photos());

                return ResponseEntity.ok(mapper.toResponse(facade.updateVisit(domainRequest, userId)));
        }

        @DeleteMapping("/visits/{id}")
        @Operation(summary = "Excluir visita", description = "Realiza exclusão lógica (soft delete) da visita técnica.")
        @ApiResponses({
                        @ApiResponse(responseCode = "204", description = "Visita excluída"),
                        @ApiResponse(responseCode = "404", description = "Visita não encontrada", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<Void> deleteVisit(
                        @Parameter(description = "ID da visita", required = true) @PathVariable Long id,
                        @AuthenticationPrincipal Jwt jwt) {

                log.info("Excluindo visita: id={}", id);
                facade.deleteVisit(id, jwt.getSubject());
                return ResponseEntity.noContent().build();
        }

        @PostMapping("/visits/{id}/photos")
        @Operation(summary = "Upload de foto", description = "Faz upload de uma foto para a visita no MinIO. A URL é armazenada na visita.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Foto adicionada"),
                        @ApiResponse(responseCode = "404", description = "Visita não encontrada", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<VisitResponse> uploadPhoto(
                        @Parameter(description = "ID da visita", required = true) @PathVariable Long id,
                        @RequestParam("file") MultipartFile file,
                        @Parameter(description = "Identificador da foto gerado pelo app (UUID), opcional. Reenviar o mesmo valor não duplica a foto na visita.") @RequestParam(value = "clientPhotoId", required = false) UUID clientPhotoId,
                        @AuthenticationPrincipal Jwt jwt) {

                log.info("Upload de foto: visitId={}, fileName={}", id, file.getOriginalFilename());
                Visit updated = facade.uploadPhoto(id, contentOf(file), clientPhotoId, jwt.getSubject());
                return ResponseEntity.ok(mapper.toResponse(updated));
        }

        /** A aplicação recebe só os bytes: o tipo de upload do Spring fica na borda. */
        private static byte[] contentOf(MultipartFile file) {
                try {
                        return file.getBytes();
                } catch (IOException e) {
                        throw new VisitBusinessException(VisitErrorCode.VISIT_PHOTO_UPLOAD_FAILED,
                                        "Não foi possível ler a foto enviada", e);
                }
        }

        @GetMapping("/visits/photos/{objectKey:.+}")
        @Operation(summary = "Proxy de foto", description = "Serve a foto da visita armazenada no MinIO, só para o dono do talhão da visita (SEC-02).")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Foto retornada"),
                        @ApiResponse(responseCode = "404", description = "Foto não encontrada")
        })
        public ResponseEntity<InputStreamResource> getPhoto(
                        @Parameter(description = "Chave do objeto no MinIO") @PathVariable String objectKey,
                        @AuthenticationPrincipal Jwt jwt) {

                log.debug("Proxy de foto: objectKey={}", objectKey);
                // Sem catch: foto de outra conta ou ausente sai 404 com corpo, e falha do storage sai 500
                // (os dois já traduzidos pelo handler global), em vez de tudo virar 404 vazio.
                MediaType mediaType = MediaType.parseMediaType(MediaTypeUtils.fromFilename(objectKey));
                return ResponseEntity.ok()
                                .contentType(mediaType)
                                .body(new InputStreamResource(facade.getPhoto(objectKey, jwt.getSubject())));
        }


        /**
         * O parâmetro {@code sort} usa os nomes do JSON ({@code ?sort=horaInicio,desc}), que o web e o app já enviam.
         * Os campos Java foram renomeados para inglês; aqui o nome do contrato vira o nome do campo antes de chegar
         * à consulta. Nome desconhecido passa como veio e a consulta o recusa como antes (400).
         */
        static Pageable sortByFieldNames(Pageable pageable) {
                if (pageable.isUnpaged() || pageable.getSort().isUnsorted()) {
                        return pageable;
                }
                Sort sort = Sort.by(pageable.getSort().stream()
                                .map(order -> order.withProperty(
                                                SORT_CONTRACT_TO_FIELD.getOrDefault(order.getProperty(), order.getProperty())))
                                .toList());
                return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);
        }
}
