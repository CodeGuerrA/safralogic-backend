package com.safralogic.backend.modules.producer.infrastructure.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;

/**
 * Repositório JPA para a entidade ProducerJpaEntity.
 */
@Repository
public interface ProducerRepository extends JpaRepository<ProducerJpaEntity, Long> {
}
