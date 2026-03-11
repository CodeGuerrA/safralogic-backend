package com.safralogic.backend.modules.agrilibrary.api.controller;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import com.safralogic.backend.modules.agrilibrary.api.dto.request.AgriculturalLibraryRequest;
import com.safralogic.backend.modules.agrilibrary.api.dto.response.AgriculturalLibraryResponse;
import com.safralogic.backend.modules.agrilibrary.api.mapper.AgriculturalLibraryMapper;
import com.safralogic.backend.modules.agrilibrary.application.facade.AgriculturalLibraryFacade;
import com.safralogic.backend.modules.agrilibrary.domain.dto.AgriculturalLibraryDto;
import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/api/v1/agricultural-libraries")
@RequiredArgsConstructor
@Tag(name = "Agricultural Library", description = "Endpoints para gerenciar o dicionário de Pragas, Doenças e Deficiências.")
public class AgriculturalLibraryController {

    private final AgriculturalLibraryFacade facade;
    private final AgriculturalLibraryMapper mapper;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Criar item", description = "Cria um novo item na biblioteca agrícola.")
    public AgriculturalLibraryResponse create(
            @RequestBody @Valid AgriculturalLibraryRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        log.info("Request to create agricultural library item");
        String userId = jwt.getSubject();
        AgriculturalLibraryDto domainDto = mapper.toDto(request, userId);
        AgriculturalLibrary entityToCreate = mapper.toEntity(domainDto);
        AgriculturalLibrary createdEntity = facade.create(entityToCreate);
        return mapper.toResponse(createdEntity);
    }

    @GetMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Buscar item", description = "Busca um item pelo seu ID.")
    @ApiResponse(responseCode = "200", description = "Item encontrado")
    @ApiResponse(responseCode = "404", description = "Item não encontrado")
    public AgriculturalLibraryResponse findById(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {
        String userId = jwt.getSubject();
        log.info("Request to find agricultural library item: id={}, userId={}", id, userId);
        AgriculturalLibrary entity = facade.findById(id, userId);
        return mapper.toResponse(entity);
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Atualizar item", description = "Atualiza os dados de um item existente.")
    @ApiResponse(responseCode = "200", description = "Item atualizado")
    @ApiResponse(responseCode = "404", description = "Item não encontrado")
    public AgriculturalLibraryResponse update(
            @PathVariable Long id,
            @RequestBody @Valid AgriculturalLibraryRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        String userId = jwt.getSubject();
        log.info("Request to update agricultural library item: id={}, userId={}", id, userId);
        AgriculturalLibraryDto domainDto = mapper.toDto(request, userId);
        AgriculturalLibrary targetEntity = mapper.toEntity(domainDto);
        AgriculturalLibrary updatedEntity = facade.update(id, userId, targetEntity);
        return mapper.toResponse(updatedEntity);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Excluir item", description = "Realiza a exclusão lógica do item.")
    @ApiResponse(responseCode = "204", description = "Item excluído")
    @ApiResponse(responseCode = "404", description = "Item não encontrado")
    public void delete(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {
        String userId = jwt.getSubject();
        log.info("Request to delete agricultural library item: id={}, userId={}", id, userId);
        facade.delete(id, userId);
    }

    @GetMapping
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Listar itens", description = "Busca itens com filtros de tipo e nome (parcial).")
    @ApiResponse(responseCode = "200", description = "Itens retornados")
    public Page<AgriculturalLibraryResponse> search(
            @Parameter(description = "Tipo de item (PEST, DISEASE, DEFICIENCY)") @RequestParam(required = false) AgriculturalLibraryType type,
            @Parameter(description = "Busca parcial pelo nome") @RequestParam(required = false) String name,
            @Parameter(hidden = true) Pageable pageable,
            @AuthenticationPrincipal Jwt jwt) {
        String userId = jwt.getSubject();
        log.info("Request to search agricultural library items: type={}, name={}, userId={}", type, name, userId);
        Page<AgriculturalLibrary> result = facade.search(userId, type, name, pageable);
        return result.map(mapper::toResponse);
    }
}
