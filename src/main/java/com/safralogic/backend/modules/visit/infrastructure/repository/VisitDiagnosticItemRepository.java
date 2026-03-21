package com.safralogic.backend.modules.visit.infrastructure.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.safralogic.backend.modules.visit.infrastructure.repository.entity.VisitDiagnosticItemJpaEntity;

public interface VisitDiagnosticItemRepository extends JpaRepository<VisitDiagnosticItemJpaEntity, Long> {}


