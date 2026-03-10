package com.safralogic.backend.modules.agrilibrary.infrastructure.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.entity.AgriculturalLibraryJpaEntity;

public interface AgriculturalLibraryRepository extends JpaRepository<AgriculturalLibraryJpaEntity, Long> {

        @Query("SELECT a FROM AgriculturalLibraryJpaEntity a WHERE a.id = :id AND a.userId = :userId")
        Optional<AgriculturalLibraryJpaEntity> findByIdAndUserId(@Param("id") Long id, @Param("userId") String userId);

        List<AgriculturalLibraryJpaEntity> findByUserId(String userId);

        @Query("SELECT a FROM AgriculturalLibraryJpaEntity a WHERE a.userId = :userId " +
                        "AND (:type IS NULL OR a.type = :type) " +
                        "AND (:name IS NULL OR LOWER(a.name) LIKE LOWER(CONCAT('%', :name, '%')))")
        Page<AgriculturalLibraryJpaEntity> search(
                        @Param("userId") String userId,
                        @Param("type") AgriculturalLibraryType type,
                        @Param("name") String name,
                        Pageable pageable);
}
