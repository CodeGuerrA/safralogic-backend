package com.safralogic.backend.modules.user.infrastructure.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.safralogic.backend.modules.user.infrastructure.repository.entity.RemoteWipeRequestJpaEntity;

@Repository
public interface RemoteWipeRequestRepository extends JpaRepository<RemoteWipeRequestJpaEntity, String> {
}
