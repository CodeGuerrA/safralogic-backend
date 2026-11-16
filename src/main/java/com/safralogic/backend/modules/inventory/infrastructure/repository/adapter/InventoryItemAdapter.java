package com.safralogic.backend.modules.inventory.infrastructure.repository.adapter;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.inventory.application.exception.InventoryBusinessException;
import com.safralogic.backend.modules.inventory.domain.dto.ItemSearch;
import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryErrorCode;
import com.safralogic.backend.modules.inventory.domain.port.InventoryItemFindPort;
import com.safralogic.backend.modules.inventory.domain.port.InventoryItemListPort;
import com.safralogic.backend.modules.inventory.domain.port.InventoryItemSavePort;
import com.safralogic.backend.modules.inventory.infrastructure.repository.InventoryItemRepository;
import com.safralogic.backend.modules.inventory.infrastructure.repository.InventoryPersistenceMapper;
import com.safralogic.backend.modules.inventory.infrastructure.repository.entity.InventoryItemJpaEntity;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;
import com.safralogic.backend.shared.pagination.SpringPages;

import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Persistência do insumo: busca, busca travada, gravação e a lista filtrada e paginada. */
@Slf4j
@Component
@RequiredArgsConstructor
public class InventoryItemAdapter implements InventoryItemFindPort, InventoryItemSavePort, InventoryItemListPort {

    private final InventoryItemRepository repository;
    private final InventoryPersistenceMapper mapper;

    @Override
    @Transactional(readOnly = true)
    public Optional<InventoryItem> findByIdAndUserId(Long id, String userId) {
        return guarded("buscar insumo", () -> repository.findByIdAndUserId(id, userId).map(mapper::toDomain));
    }

    @Override
    @Transactional
    public Optional<InventoryItem> lockByIdAndUserId(Long id, String userId) {
        return guarded("travar insumo", () -> repository.lockByIdAndUserId(id, userId).map(mapper::toDomain));
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsActiveByFarmIdAndNameIgnoreCase(Long farmId, String name, Long exceptItemId) {
        return guarded("conferir nome do insumo", () -> repository.existsByFarmAndName(farmId, name, exceptItemId == null ? -1L : exceptItemId));
    }

    @Override
    @Transactional
    public InventoryItem save(InventoryItem item) {
        return guarded("gravar insumo", () -> mapper.toDomain(repository.saveAndFlush(mapper.toEntity(item))));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<InventoryItem> search(String userId, ItemSearch search, PageQuery pageQuery) {
        Pageable pageable = SpringPages.toPageable(pageQuery);
        Page<InventoryItemJpaEntity> page = guarded("listar insumos",
                () -> repository.findAll(specification(userId, search), pageable));
        return new PageResult<>(page.getContent().stream().map(mapper::toDomain).toList(), page.getTotalElements());
    }

    private Specification<InventoryItemJpaEntity> specification(String userId, ItemSearch search) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("userId"), userId));
            if (search.farmId() != null) {
                predicates.add(cb.equal(root.get("farmId"), search.farmId()));
            }
            if (search.farmIds() != null) {
                // lista vazia: IN () não é válido em todo banco, e "nenhuma fazenda" não casa com nada
                predicates.add(search.farmIds().isEmpty() ? cb.disjunction() : root.get("farmId").in(search.farmIds()));
            }
            if (search.name() != null && !search.name().isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("name")), "%" + escapeLike(search.name().trim().toLowerCase()) + "%", '\\'));
            }
            if (search.belowMinimumOnly()) {
                predicates.add(cb.isNotNull(root.get("minimumBalance")));
                predicates.add(cb.lessThan(root.get("balance"), root.<java.math.BigDecimal>get("minimumBalance")));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    /** O termo digitado não vira curinga: % e _ valem como letra. */
    private static String escapeLike(String term) {
        return term.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private <T> T guarded(String action, java.util.function.Supplier<T> work) {
        try {
            return work.get();
        } catch (DataAccessException e) {
            log.error("Falha ao {}: {}", action, e.getMessage(), e);
            throw new InventoryBusinessException(InventoryErrorCode.INVENTORY_PERSISTENCE_FAILED,
                    "Falha ao " + action, e);
        }
    }
}
