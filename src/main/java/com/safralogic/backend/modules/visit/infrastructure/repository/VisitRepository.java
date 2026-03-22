package com.safralogic.backend.modules.visit.infrastructure.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.safralogic.backend.modules.visit.infrastructure.repository.entity.VisitJpaEntity;

/**
 * Repositório JPA para a entidade de Visita.
 * Gerencia as operações de persistência das visitas técnicas.
 */
@Repository
public interface VisitRepository extends JpaRepository<VisitJpaEntity, Long> {

    /**
     * Busca todas as visitas de um talhão específico, ordenadas pela data e hora de
     * início mais recentes.
     *
     * @param fieldId  ID do talhão para filtragem.
     * @param pageable Configurações de paginação e ordenação.
     * @return Uma página de {@link VisitJpaEntity}.
     */
    @Query("SELECT v FROM VisitJpaEntity v WHERE v.fieldId = :fieldId ORDER BY v.date DESC, v.horaInicio DESC")
    Page<VisitJpaEntity> findAllByFieldId(@Param("fieldId") Long fieldId, Pageable pageable);

    /**
     * Busca todas as visitas de um ciclo específico, ordenadas pela data e hora de
     * início mais recentes.
     *
     * @param cycleId  ID do ciclo para filtragem.
     * @param pageable Configurações de paginação e ordenação.
     * @return Uma página de {@link VisitJpaEntity}.
     */
    @Query("SELECT v FROM VisitJpaEntity v WHERE v.cycleId = :cycleId ORDER BY v.date DESC, v.horaInicio DESC")
    Page<VisitJpaEntity> findAllByCycleId(@Param("cycleId") Long cycleId, Pageable pageable);
}
