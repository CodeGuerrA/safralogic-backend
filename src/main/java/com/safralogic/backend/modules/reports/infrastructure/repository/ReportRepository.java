package com.safralogic.backend.modules.reports.infrastructure.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.UUID;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.reports.domain.enums.ReportFailureCode;
import com.safralogic.backend.modules.reports.domain.enums.ReportStatus;
import com.safralogic.backend.modules.reports.infrastructure.repository.entity.ReportJpaEntity;

public interface ReportRepository extends JpaRepository<ReportJpaEntity, Long> {

    /** Só os relatórios de quem está pedindo — o dono é o filtro, não um detalhe. */
    List<ReportJpaEntity> findAllByGeneratedByOrderByCreatedAtDesc(String generatedBy);

    /** Página do histórico do dono; o total sai de um COUNT filtrado pelo mesmo dono. */
    Page<ReportJpaEntity> findAllByGeneratedBy(String generatedBy, Pageable pageable);

    /**
     * Página do histórico do dono filtrada por um texto já normalizado (minúsculas, sem acento, curingas escapados
     * com "!", embrulhado em %...%) ou por ids de talhão e de safra que os módulos donos já casaram com o mesmo
     * texto. O dono é a primeira condição e o texto entra por parâmetro, nunca concatenado; o OR fica entre
     * parênteses, então a busca só estreita o conjunto do dono. translate() tira os acentos sem depender da
     * extensão unaccent. A tabela consultada é só a de relatórios: nenhuma entidade de outro módulo entra aqui.
     * As listas nunca vêm vazias (o adaptador põe {@code NO_ID}), porque IN com lista vazia não é SQL válido.
     */
    @Query("""
            SELECT r FROM ReportJpaEntity r
            WHERE r.generatedBy = :owner
              AND (cast(function('translate', lower(r.fileName), :accents, :plain) as string) LIKE :pattern ESCAPE '!'
                OR r.fieldId IN :fieldIds
                OR r.cycleId IN :cycleIds)
            """)
    Page<ReportJpaEntity> searchByOwner(@Param("owner") String owner, @Param("pattern") String pattern,
            @Param("accents") String accents, @Param("plain") String plain,
            @Param("fieldIds") Collection<Long> fieldIds, @Param("cycleIds") Collection<Long> cycleIds,
            Pageable pageable);

    /**
     * Busca pelo par (id, dono). Um id de outro usuário simplesmente não é
     * encontrado, então o controller devolve 404 sem precisar comparar nada —
     * a autorização fica na consulta, onde não dá para esquecer.
     */
    Optional<ReportJpaEntity> findByIdAndGeneratedBy(Long id, String generatedBy);

    /** Sempre restrita a quem gerou: o UUID sozinho nunca localiza o relatório de outra pessoa. */
    Optional<ReportJpaEntity> findByGeneratedByAndClientRequestId(String generatedBy, UUID clientRequestId);

    /** COUNT filtrado pelo dono e pela situação; o enum passa pelo conversor, como no resto da tabela. */
    long countByGeneratedByAndStatus(String generatedBy, ReportStatus status);

    /**
     * Uma ida ao banco para todos os presos em geração. Grava updated_at à mão (o UPDATE em lote não passa
     * pelo @PreUpdate), no mesmo fuso de BrazilDateTime, para a mudança entrar no feed de sincronização.
     */
    @Modifying
    @Transactional
    @Query("UPDATE ReportJpaEntity r SET r.status = :failed, r.failureCode = :reason, r.updatedAt = :now"
            + " WHERE r.status = :generating AND r.createdAt < :cutoff")
    int failStatusCreatedBefore(@Param("generating") ReportStatus generating, @Param("failed") ReportStatus failed,
            @Param("reason") ReportFailureCode reason, @Param("cutoff") LocalDateTime cutoff,
            @Param("now") LocalDateTime now);
}
