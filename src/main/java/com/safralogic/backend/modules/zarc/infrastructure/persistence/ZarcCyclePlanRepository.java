package com.safralogic.backend.modules.zarc.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

interface ZarcCyclePlanRepository extends JpaRepository<ZarcCyclePlanJpaEntity, Long> {
}
