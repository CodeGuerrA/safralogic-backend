package com.safralogic.backend.modules.reports.infrastructure.repository;

import java.util.UUID;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.safralogic.backend.modules.reports.infrastructure.repository.entity.ReportJpaEntity;

public interface ReportRepository extends JpaRepository<ReportJpaEntity, Long> {

    /** Só os relatórios de quem está pedindo — o dono é o filtro, não um detalhe. */
    List<ReportJpaEntity> findAllByGeneratedByOrderByCreatedAtDesc(String generatedBy);

    /** Página do histórico do dono; o total sai de um COUNT filtrado pelo mesmo dono. */
    Page<ReportJpaEntity> findAllByGeneratedBy(String generatedBy, Pageable pageable);

    /**
     * Busca pelo par (id, dono). Um id de outro usuário simplesmente não é
     * encontrado, então o controller devolve 404 sem precisar comparar nada —
     * a autorização fica na consulta, onde não dá para esquecer.
     */
    Optional<ReportJpaEntity> findByIdAndGeneratedBy(Long id, String generatedBy);

    /** Sempre restrita a quem gerou: o UUID sozinho nunca localiza o relatório de outra pessoa. */
    Optional<ReportJpaEntity> findByGeneratedByAndClientRequestId(String generatedBy, UUID clientRequestId);
}
